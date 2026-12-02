package edu.campus.library.web;

import edu.campus.library.App;
import edu.campus.library.infra.persistence.InMemoryRepositoryFactory;
import edu.campus.library.infra.persistence.sqlite.SqliteRepositoryFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static edu.campus.library.TestFixtures.DAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every endpoint over real HTTP: status codes, JSON bodies and the business rules behind them. */
class ApiServerTest {
    @TempDir
    Path dir;

    private final ByteArrayOutputStream console = new ByteArrayOutputStream();
    private final HttpClient http = HttpClient.newHttpClient();
    private ApiServer server;

    record Res(int status, String body) {
        boolean has(String text) {
            return body.contains(text);
        }
    }

    @BeforeEach
    void start() {
        server = App.startWeb(new InMemoryRepositoryFactory(), DAY, 0,
                new PrintStream(console, true, StandardCharsets.UTF_8), "memory");
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    private Res call(String method, String path, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path));
        HttpRequest.BodyPublisher pub = body == null
                ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        if (body != null) {
            b.header("Content-Type", "application/json");
        }
        HttpResponse<String> r = http.send(b.method(method, pub).build(), HttpResponse.BodyHandlers.ofString());
        return new Res(r.statusCode(), r.body());
    }

    private Res get(String path) throws Exception {
        return call("GET", path, null);
    }

    private Res post(String path, String json) throws Exception {
        return call("POST", path, json);
    }

    @Test
    void websiteAndHealth() throws Exception {
        Res home = get("/");
        assertEquals(200, home.status());
        assertTrue(home.has("<title>Campus Library</title>"));
        assertEquals(200, get("/app.js").status());
        assertEquals(200, get("/styles.css").status());
        assertEquals(200, get("/favicon.svg").status());
        Res health = get("/api/health");
        assertTrue(health.has("\"version\":\"" + ApiServer.VERSION + "\"") && health.has("\"uptimeSeconds\":") && health.has("\"startedAt\":"));
        assertTrue(health.has("\"status\":\"ok\"") && health.has("\"store\":\"memory\"") && health.has("2026-09-01"));
    }

    @Test
    void dashboardStats() throws Exception {
        Res before = get("/api/stats");
        assertTrue(before.has("\"books\":6") && before.has("\"available\":6") && before.has("\"members\":3"));
        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}");
        post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-2\",\"reserveOnly\":true}");
        post("/api/reservations", "{\"memberId\":\"M-1\",\"roomId\":\"RM-1\",\"from\":10,\"to\":11}");
        Res after = get("/api/stats");
        assertTrue(after.has("\"available\":4") && after.has("\"borrowed\":1") && after.has("\"reserved\":1"));
        assertTrue(after.has("\"roomBookingsToday\":1") && after.has("\"finesOwed\":\"0.00\""));
        post("/api/clock/advance", "{\"days\":12}");
        assertTrue(get("/api/stats").has("\"dueSoon\":1"));
        post("/api/clock/advance", "{\"days\":5}");
        assertTrue(get("/api/stats").has("\"overdue\":1"));
    }

    @Test
    void bookCrud() throws Exception {
        assertTrue(get("/api/books").has("\"id\":\"B-1\""));
        assertTrue(get("/api/books?q=harari").has("Sapiens"));
        assertTrue(!get("/api/books?q=harari").has("Clean Architecture"));

        Res created = post("/api/books", "{\"section\":\"Art/Painting\",\"title\":\"Ways of Seeing\",\"author\":\"John Berger\",\"year\":1972}");
        assertEquals(201, created.status());
        assertTrue(created.has("\"section\":\"Art/Painting\"") && created.has("\"available\":true"));
        String id = created.body().replaceAll(".*\"id\":\"(B-\\d+)\".*", "$1");

        assertTrue(get("/api/books/" + id).has("Ways of Seeing"));
        Res updated = call("PUT", "/api/books/" + id, "{\"title\":\"Ways of Seeing\",\"author\":\"J. Berger\",\"year\":1973}");
        assertEquals(200, updated.status());
        assertTrue(updated.has("\"year\":1973") && updated.has("J. Berger"));
        assertEquals(204, call("DELETE", "/api/books/" + id, null).status());
        assertEquals(404, get("/api/books/" + id).status());
        assertEquals(400, post("/api/books", "{\"section\":\"Art\",\"title\":\"\",\"author\":\"x\",\"year\":2000}").status());
        assertEquals(400, post("/api/books", "{\"title\":\"t\",\"author\":\"x\",\"year\":2000}").status());

        assertTrue(get("/api/catalogue/tree").has("[Computing] (3 books)"));
        assertTrue(get("/api/catalogue/authors").has("Robert C. Martin"));
        Res imported = call("POST", "/api/books/import?format=csv", "s,t,a,y\nArt,SPQR,Mary Beard,2015\nbad line\n");
        assertTrue(imported.has("\"imported\":1") && imported.has("line 3"));
    }

    @Test
    void memberCrudAndFines() throws Exception {
        Res created = post("/api/members", "{\"name\":\"Nur Ali\",\"email\":\"nur@campus.edu\",\"type\":\"student\"}");
        assertEquals(201, created.status());
        String id = created.body().replaceAll(".*\"id\":\"(M-\\d+)\".*", "$1");
        assertTrue(get("/api/members").has("Nur Ali"));
        assertTrue(call("PUT", "/api/members/" + id, "{\"name\":\"Nur Alieva\",\"email\":\"nur.a@campus.edu\"}").has("Nur Alieva"));
        assertEquals(400, post("/api/members", "{\"name\":\"X\",\"email\":\"bad\",\"type\":\"STUDENT\"}").status());
        assertEquals(400, post("/api/members", "{\"name\":\"X\",\"email\":\"x@y\",\"type\":\"ALIEN\"}").status());

        // a loan blocks deletion, a fine blocks it too, paying clears it
        String loan = post("/api/loans", "{\"memberId\":\"" + id + "\",\"bookId\":\"B-1\"}").body()
                .replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        assertEquals(409, call("DELETE", "/api/members/" + id, null).status());
        post("/api/clock/advance", "{\"days\":20}");
        assertTrue(post("/api/loans/" + loan + "/return", null).has("\"fine\":\"3.00\""));
        assertEquals(409, call("DELETE", "/api/members/" + id, null).status());
        assertTrue(post("/api/members/" + id + "/payments", "{\"amount\":\"3.00\"}").has("\"paid\":\"3.00\""));
        assertEquals(204, call("DELETE", "/api/members/" + id, null).status());
        assertEquals(404, get("/api/members/" + id).status());
    }

    @Test
    void loanLifecycleOverHttp() throws Exception {
        Res reserved = post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-2\",\"reserveOnly\":true}");
        assertEquals(201, reserved.status());
        assertTrue(reserved.has("\"state\":\"RESERVED\"") && reserved.has("Clean Architecture"));
        String id = reserved.body().replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");

        assertEquals(409, post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-2\"}").status(), "already reserved");
        assertTrue(post("/api/loans/" + id + "/pickup", null).has("\"state\":\"BORROWED\""));
        assertTrue(post("/api/loans/" + id + "/renew", null).has("\"renewals\":1"));
        assertEquals(409, post("/api/loans/" + id + "/renew", null).status(), "second renewal refused");

        post("/api/clock/advance", "{\"days\":40}");
        assertTrue(post("/api/loans/overdue-scan", null).has(id));
        assertTrue(get("/api/loans/" + id).has("\"state\":\"OVERDUE\"") && get("/api/loans/" + id).has("\"daysLate\":12"));
        assertTrue(console.toString(StandardCharsets.UTF_8).contains("Overdue notice"));
        assertTrue(post("/api/loans/" + id + "/return", null).has("\"state\":\"RETURNED\""));
        assertTrue(get("/api/loans?memberId=M-1&state=RETURNED").has(id));
        assertTrue(get("/api/activity").body().contains("RENEWED"));

        String other = post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-4\",\"reserveOnly\":true}").body()
                .replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        assertTrue(post("/api/loans/" + other + "/cancel", null).has("CANCELLED"));
        Res refused = post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-3\"}");
        assertEquals(409, refused.status(), "M-1 now owes 6.00, over the 5.00 limit");
        assertTrue(refused.has("Unpaid fines"));
        assertEquals(400, post("/api/loans", "{not json").status());
        assertEquals(404, post("/api/loans/L-404/return", null).status());
        assertEquals(400, post("/api/loans", "{\"memberId\":\"M-1\"}").status());
    }

    @Test
    void roomBookingProxyAndUndo() throws Exception {
        assertTrue(get("/api/rooms").has("Faculty Seminar Room"));
        Res refused = post("/api/reservations", "{\"memberId\":\"M-1\",\"roomId\":\"RM-3\",\"date\":\"2026-09-02\",\"from\":9,\"to\":10}");
        assertEquals(403, refused.status());
        assertTrue(refused.has("staff only"));

        Res booked = post("/api/reservations", "{\"memberId\":\"M-1\",\"roomId\":\"RM-1\",\"date\":\"2026-09-02\",\"from\":10,\"to\":12,\"purpose\":\"exam prep\"}");
        assertEquals(201, booked.status());
        String id = booked.body().replaceAll(".*\"id\":\"(R-\\d+)\".*", "$1");
        assertEquals(409, post("/api/reservations", "{\"memberId\":\"M-3\",\"roomId\":\"RM-1\",\"date\":\"2026-09-02\",\"from\":11,\"to\":13}").status());
        assertEquals(400, post("/api/reservations", "{\"memberId\":\"M-3\",\"roomId\":\"RM-1\",\"date\":\"2026-09-02\",\"from\":9,\"to\":14}").status());
        assertEquals(400, post("/api/reservations", "{\"memberId\":\"M-3\",\"roomId\":\"RM-1\",\"date\":\"tomorrow\",\"from\":9,\"to\":10}").status());
        assertTrue(get("/api/reservations?date=2026-09-02").has("Study Room A"));

        assertEquals(204, call("DELETE", "/api/reservations/" + id, null).status());
        assertTrue(!get("/api/reservations?date=2026-09-02").has(id));
        assertTrue(get("/api/undo").has("cancel reservation " + id));
        assertTrue(post("/api/undo", null).has("cancel reservation"));
        assertTrue(get("/api/reservations?date=2026-09-02").has("exam prep"));
        post("/api/undo", null);
        assertTrue(post("/api/undo", null).has("\"undone\":\"\""));
        assertTrue(get("/api/clock").has("2026-09-01"));
    }

    @Test
    void sqliteStoreKeepsDataAcrossRestarts() throws Exception {
        server.stop();
        server = App.startWeb(new SqliteRepositoryFactory(dir.resolve("lib.db")), DAY, 0,
                new PrintStream(console, true, StandardCharsets.UTF_8), "sqlite");
        assertTrue(get("/api/health").has("\"store\":\"sqlite\""));
        post("/api/members", "{\"name\":\"Persisted Reader\",\"email\":\"p@campus.edu\",\"type\":\"STAFF\"}");
        post("/api/loans", "{\"memberId\":\"M-3\",\"bookId\":\"B-6\"}");
        server.stop();

        server = App.startWeb(new SqliteRepositoryFactory(dir.resolve("lib.db")), DAY, 0,
                new PrintStream(console, true, StandardCharsets.UTF_8), "sqlite");
        assertTrue(get("/api/members").has("Persisted Reader"));
        assertTrue(get("/api/loans").has("\"bookId\":\"B-6\""));
        assertTrue(get("/api/books/B-6").has("\"available\":false"));
    }

    @Test
    void booksCanBeSortedAndFilteredByAvailability() throws Exception {
        String byTitle = get("/api/books?sort=title").body();
        assertTrue(byTitle.indexOf("Clean Architecture") < byTitle.indexOf("Sapiens"));
        String byYearDesc = get("/api/books?sort=year&order=desc").body();
        assertTrue(byYearDesc.indexOf("\"title\":\"Head First Design Patterns\"") < byYearDesc.indexOf("\"title\":\"Design Patterns\""));
        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}");
        assertTrue(!get("/api/books?available=true").has("\"id\":\"B-1\""));
        assertTrue(get("/api/books?available=false").has("\"id\":\"B-1\""));
        assertEquals(400, get("/api/books?sort=colour").status());
    }

    @Test
    void memberLoanHistory() throws Exception {
        post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-1\"}");
        post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-4\",\"reserveOnly\":true}");
        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-5\"}");
        Res history = get("/api/members/M-2/loans");
        assertEquals(200, history.status());
        assertTrue(history.has("\"bookId\":\"B-1\"") && history.has("\"bookId\":\"B-4\"") && !history.has("B-5"));
        assertEquals(404, get("/api/members/M-404/loans").status());
    }

    @Test
    void membersCanBeSearchedAndFilteredByType() throws Exception {
        assertTrue(get("/api/members?q=aigerim").has("Aigerim") && !get("/api/members?q=aigerim").has("Petrova"));
        Res staff = get("/api/members?type=staff");
        assertTrue(staff.has("Petrova") && !staff.has("Aigerim"));
        assertEquals("[]", get("/api/members?q=nobody").body());
    }

    @Test
    void booksAndLoansExportAsCsv() throws Exception {
        post("/api/books", "{\"section\":\"Art\",\"title\":\"Patterns, \\\"2nd\\\" ed\",\"author\":\"X\",\"year\":2001}");
        Res books = get("/api/export/books.csv");
        assertEquals(200, books.status());
        assertTrue(books.body().startsWith("id,title,author,year,section,available\r\n"));
        assertTrue(books.has("B-1,Design Patterns,\"Gamma, Helm, Johnson, Vlissides\",1994,Science/Computing,true"));
        assertTrue(books.has("\"Patterns, \"\"2nd\"\" ed\""));
        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-2\"}");
        Res loans = get("/api/export/loans.csv");
        assertTrue(loans.body().startsWith("id,book,member,state,created,due,returned,fine"));
        assertTrue(loans.has("Clean Architecture,Aigerim Sadykova,BORROWED,2026-09-01,2026-09-15,,0.00"));
    }

    @Test
    void deactivatedMemberCannotBorrowOrBookUntilReactivated() throws Exception {
        assertTrue(call("PUT", "/api/members/M-1/active", "{\"active\":false}").has("\"active\":false"));
        Res loan = post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}");
        assertEquals(409, loan.status());
        assertTrue(loan.has("not active"));
        assertEquals(403, post("/api/reservations", "{\"memberId\":\"M-1\",\"roomId\":\"RM-1\",\"from\":9,\"to\":10}").status());
        assertTrue(call("PUT", "/api/members/M-1/active", "{\"active\":true}").has("\"active\":true"));
        assertEquals(201, post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}").status());
        assertEquals(400, call("PUT", "/api/members/M-1/active", "{}").status());
    }

    @Test
    void statsPerTopLevelSection() throws Exception {
        Res before = get("/api/stats/sections");
        assertTrue(before.has("\"section\":\"Science\"") && before.has("\"section\":\"Humanities\""));
        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-5\"}");
        assertTrue(get("/api/stats/sections").has("{\"section\":\"Humanities\",\"books\":2,\"available\":1}"));
    }

    @Test
    void mostBorrowedBooks() throws Exception {
        String l1 = post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-4\"}").body().replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        post("/api/loans/" + l1 + "/return", null);
        post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-4\"}");
        post("/api/loans", "{\"memberId\":\"M-3\",\"bookId\":\"B-6\"}");
        String cancelled = post("/api/loans", "{\"memberId\":\"M-3\",\"bookId\":\"B-2\",\"reserveOnly\":true}").body().replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        post("/api/loans/" + cancelled + "/cancel", null);
        String popular = get("/api/stats/popular?limit=2").body();
        assertTrue(popular.startsWith("[{") && popular.indexOf("B-4") < popular.indexOf("B-6"), popular);
        assertTrue(popular.contains("\"loans\":2") && !popular.contains("B-2"), popular);
    }

    @Test
    void loansDueSoonAndOverdue() throws Exception {
        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}");
        post("/api/loans", "{\"memberId\":\"M-3\",\"bookId\":\"B-2\"}");
        assertEquals("[]", get("/api/loans/due?days=3").body());
        post("/api/clock/advance", "{\"days\":12}");
        Res soon = get("/api/loans/due?days=3");
        assertTrue(soon.has("\"bookId\":\"B-1\"") && !soon.has("\"bookId\":\"B-2\""), "student due in 2 days, staff in 16");
        assertEquals(400, get("/api/loans/due?days=abc").status());
    }

    @Test
    void unknownApiAddressesAnswerWithJson() throws Exception {
        Res missing = get("/api/does-not-exist");
        assertEquals(404, missing.status());
        assertTrue(missing.has("\"error\":\"Endpoint GET /api/does-not-exist not found\""), missing.body());
        Res notFoundBook = get("/api/books/B-404");
        assertTrue(notFoundBook.has("\"error\":\"No book B-404\""), "domain 404 keeps its own message");
    }

    @Test
    void waitlistOverHttp() throws Exception {
        assertEquals(409, post("/api/holds", "{\"memberId\":\"M-2\",\"bookId\":\"B-1\"}").status(),
                "a book on the shelf needs no waitlist");
        String loan = post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}").body()
                .replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        Res joined = post("/api/holds", "{\"memberId\":\"M-2\",\"bookId\":\"B-1\"}");
        assertEquals(201, joined.status());
        assertTrue(joined.has("\"status\":\"WAITING\"") && joined.has("\"position\":1"));
        assertTrue(post("/api/holds", "{\"memberId\":\"M-3\",\"bookId\":\"B-1\"}").has("\"position\":2"));
        assertEquals(409, post("/api/holds", "{\"memberId\":\"M-2\",\"bookId\":\"B-1\"}").status(), "already waiting");
        assertTrue(get("/api/books/B-1").has("\"waitlist\":2"));

        post("/api/loans/" + loan + "/return", null);
        Res queue = get("/api/holds?bookId=B-1");
        assertTrue(queue.has("\"status\":\"READY\"") && queue.has("\"memberId\":\"M-2\""));
        assertEquals(409, post("/api/loans", "{\"memberId\":\"M-3\",\"bookId\":\"B-1\"}").status(),
                "kept for the first reader in the queue");
        assertEquals(201, post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-1\"}").status());
        assertTrue(get("/api/holds?memberId=M-2").has("\"status\":\"FULFILLED\""));

        String hold = get("/api/holds?memberId=M-3").body().replaceAll(".*\"id\":\"(H-\\d+)\".*", "$1");
        Res left = call("DELETE", "/api/holds/" + hold, null);
        assertEquals(200, left.status());
        assertTrue(left.has("\"status\":\"CANCELLED\""));
        assertTrue(get("/api/activity").has("UNWAITLIST"));
        assertEquals(404, call("DELETE", "/api/holds/H-404", null).status());
        assertEquals(400, post("/api/holds", "{\"memberId\":\"M-2\"}").status());
    }

    @Test
    void bookDescriptionAndCover() throws Exception {
        Res created = post("/api/books", "{\"section\":\"Art\",\"title\":\"Ways of Seeing\",\"author\":\"John Berger\",\"year\":1972,"
                + "\"description\":\"Essays on how we look at art.\",\"coverUrl\":\"https://example.org/ways.jpg\"}");
        assertEquals(201, created.status());
        assertTrue(created.has("\"description\":\"Essays on how we look at art.\"") && created.has("\"coverUrl\":\"https://example.org/ways.jpg\""));
        String id = created.body().replaceAll(".*\"id\":\"(B-\\d+)\".*", "$1");
        Res edited = call("PUT", "/api/books/" + id, "{\"title\":\"Ways of Seeing\",\"author\":\"John Berger\",\"year\":1973}");
        assertTrue(edited.has("\"year\":1973") && edited.has("example.org/ways.jpg"), "leaving the fields out keeps them");
        assertTrue(call("PUT", "/api/books/" + id, "{\"title\":\"Ways of Seeing\",\"author\":\"John Berger\",\"year\":1973,\"coverUrl\":\"\"}")
                .has("\"coverUrl\":\"\""));
        assertEquals(400, post("/api/books", "{\"section\":\"Art\",\"title\":\"X\",\"author\":\"Y\",\"year\":2000,\"coverUrl\":\"ftp://x\"}").status());
        assertTrue(!get("/api/books").has("\"title\":\"X\""), "a refused cover adds nothing");
        assertTrue(get("/api/books/B-1").has("\"description\":\"\""));
    }

    @Test
    void monthlyReport() throws Exception {
        String loan = post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}").body()
                .replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-2\"}");
        post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-4\"}");
        post("/api/reservations", "{\"memberId\":\"M-1\",\"roomId\":\"RM-2\",\"from\":9,\"to\":12}");
        post("/api/clock/advance", "{\"days\":20}");
        post("/api/loans/" + loan + "/return", null);

        Res r = get("/api/reports?months=3");
        assertEquals(200, r.status());
        assertTrue(r.has("\"from\":\"2026-07-01\"") && r.has("\"to\":\"2026-09-21\""));
        assertTrue(r.has("{\"month\":\"2026-09\",\"count\":3}"), r.body());
        assertTrue(r.has("{\"month\":\"2026-09\",\"amount\":") && !r.has("\"amount\":0.00}]"), "a late return was fined");
        assertTrue(r.body().indexOf("\"roomId\":\"RM-2\"") < r.body().indexOf("\"roomId\":\"RM-1\""), "RM-2 was booked, so it ranks first");
        assertTrue(r.has("\"hours\":3") && r.has("{\"memberId\":\"M-1\",\"name\":"));
        assertTrue(get("/api/reports").has("\"from\":\"2026-04-01\""), "six months by default");
        assertEquals(400, get("/api/reports?months=0").status());
        assertEquals(400, get("/api/reports?months=abc").status());
    }

    @Test
    void openApiDocumentListsEveryEndpoint() throws Exception {
        Res doc = get("/api/openapi.json");
        assertEquals(200, doc.status());
        assertTrue(doc.has("\"openapi\": \"3.0.3\"") && doc.has("\"version\": \"" + ApiServer.VERSION + "\""));
        for (String path : new String[] {"/api/books/{id}", "/api/holds", "/api/reports", "/api/loans/{id}/return",
                "/api/reservations", "/api/members/{id}/payments", "/api/auth/login"}) {
            assertTrue(doc.has("\"" + path + "\""), path);
        }
    }

    @Test
    void noticesSentToMembersAreListed() throws Exception {
        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}");
        assertEquals("[]", get("/api/notices").body());
        post("/api/clock/advance", "{\"days\":20}");
        post("/api/loans/overdue-scan", null);
        Res all = get("/api/notices");
        assertTrue(all.has("\"memberId\":\"M-1\"") && all.has("\"channel\":\"email\"") && all.has("\"date\":\"2026-09-21\""), all.body());
        assertTrue(get("/api/notices?channel=sms").has("\"channel\":\"sms\"") && !get("/api/notices?channel=sms").has("\"email\""));
        assertEquals("[]", get("/api/notices?memberId=M-2").body());
    }

    @Test
    void isbnAndCopiesOverHttp() throws Exception {
        Res created = post("/api/books", "{\"section\":\"Science/Computing\",\"title\":\"Refactoring\",\"author\":\"Martin Fowler\","
                + "\"year\":1999,\"isbn\":\"978-0-201-48567-7\",\"copies\":2}");
        assertEquals(201, created.status(), created.body());
        assertTrue(created.has("\"isbn\":\"9780201485677\"") && created.has("\"copies\":2") && created.has("\"copiesFree\":2"));
        String id = created.body().replaceAll(".*\"id\":\"(B-\\d+)\".*", "$1");
        assertTrue(get("/api/books/isbn/978-0201485677").has("\"id\":\"" + id + "\""));
        assertTrue(get("/api/books?q=485677").has("\"id\":\"" + id + "\""), "search finds part of an ISBN");

        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"" + id + "\"}");
        Res one = get("/api/books/" + id);
        assertTrue(one.has("\"copiesFree\":1") && one.has("\"available\":true"));
        assertEquals(201, post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"" + id + "\"}").status());
        assertEquals(409, post("/api/loans", "{\"memberId\":\"M-3\",\"bookId\":\"" + id + "\"}").status());
        assertEquals(409, call("PUT", "/api/books/" + id, "{\"title\":\"Refactoring\",\"author\":\"Martin Fowler\",\"year\":1999,\"copies\":1}").status(),
                "two copies are out");
        assertTrue(call("PUT", "/api/books/" + id, "{\"title\":\"Refactoring\",\"author\":\"Martin Fowler\",\"year\":1999,\"copies\":3}")
                .has("\"copiesFree\":1"));
        assertEquals(400, post("/api/books", "{\"section\":\"Art\",\"title\":\"X\",\"author\":\"Y\",\"year\":2000,\"isbn\":\"123\"}").status());
        assertEquals(409, post("/api/books", "{\"section\":\"Art\",\"title\":\"X\",\"author\":\"Y\",\"year\":2000,\"isbn\":\"9780201485677\"}").status());
        assertEquals(404, get("/api/books/isbn/9780306406157").status());
    }

    @Test
    void bookingsForAWeek() throws Exception {
        post("/api/reservations", "{\"memberId\":\"M-1\",\"roomId\":\"RM-1\",\"date\":\"2026-09-03\",\"from\":14,\"to\":16}");
        post("/api/reservations", "{\"memberId\":\"M-2\",\"roomId\":\"RM-2\",\"date\":\"2026-09-03\",\"from\":9,\"to\":10}");
        post("/api/reservations", "{\"memberId\":\"M-1\",\"roomId\":\"RM-1\",\"date\":\"2026-09-12\",\"from\":9,\"to\":10}");
        Res week = get("/api/reservations?from=2026-08-31");
        assertEquals(200, week.status());
        assertTrue(week.has("2026-09-03") && !week.has("2026-09-12"), "seven days by default");
        assertTrue(week.body().indexOf("\"startHour\":9") < week.body().indexOf("\"startHour\":14"), "earliest first");
        assertTrue(get("/api/reservations?from=2026-09-01&to=2026-09-30").has("2026-09-12"));
        assertEquals(400, get("/api/reservations?from=2026-09-10&to=2026-09-01").status());
        assertEquals(400, get("/api/reservations?from=2026-09-01&to=2026-12-01").status());
    }

    @Test
    void lendingRulesCanBeChanged() throws Exception {
        Res defaults = get("/api/settings");
        assertTrue(defaults.has("\"student\":{\"loanDays\":14,\"maxLoans\":3") && defaults.has("\"fineLimit\":\"5.00\""), defaults.body());
        String rules = "{\"student\":{\"loanDays\":7,\"maxLoans\":1,\"finePerDay\":1.00,\"graceDays\":0,\"fineCap\":20},"
                + "\"staff\":{\"loanDays\":28,\"maxLoans\":10,\"finePerDay\":0.25,\"graceDays\":2,\"fineCap\":10},\"fineLimit\":5}";
        Res saved = call("PUT", "/api/settings", rules);
        assertEquals(200, saved.status(), saved.body());
        assertTrue(saved.has("\"loanDays\":7") && saved.has("\"finePerDay\":\"1.00\""));

        Res loan = post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}");
        assertTrue(loan.has("\"dueDate\":\"2026-09-08\""), "students now keep books 7 days: " + loan.body());
        assertEquals(409, post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-2\"}").status(), "limit is now one book");
        String id = loan.body().replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        post("/api/clock/advance", "{\"days\":10}");
        assertTrue(post("/api/loans/" + id + "/return", null).has("\"fine\":\"3.00\""), "3 late days at 1.00");

        assertEquals(400, call("PUT", "/api/settings", rules.replace("\"loanDays\":7", "\"loanDays\":0")).status());
        assertEquals(400, call("PUT", "/api/settings", "{\"fineLimit\":5}").status());
        assertTrue(post("/api/settings/reset", null).has("\"loanDays\":14"));
        assertTrue(get("/api/activity").has("SETTINGS"));
    }

    @Test
    void activityCanBeFilteredAndExported() throws Exception {
        String loan = post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}").body()
                .replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        post("/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-2\"}");
        post("/api/clock/advance", "{\"days\":3}");
        post("/api/loans/" + loan + "/return", null);

        Res borrowed = get("/api/activity?type=borrowed");
        assertTrue(borrowed.has("BORROWED") && !borrowed.has("RETURNED"));
        assertTrue(get("/api/activity?q=member=M-2").has("M-2") && !get("/api/activity?q=member=M-2").has("member=M-1"));
        Res later = get("/api/activity?from=2026-09-02");
        assertTrue(later.has("RETURNED") && !later.has("BORROWED"), later.body());
        assertEquals("[]", get("/api/activity?to=2026-08-31").body());
        assertEquals(400, get("/api/activity?from=yesterday").status());

        Res csv = get("/api/export/activity.csv?type=returned");
        assertTrue(csv.body().startsWith("date,type,details") && csv.has("2026-09-04,RETURNED,loan=" + loan), csv.body());
    }

    @Test
    void backupDownloadAndRestoreOverHttp() throws Exception {
        post("/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}");
        Res backup = get("/api/backup");
        assertEquals(200, backup.status());
        assertTrue(backup.has("\"app\":\"campus-library\"") && backup.has("\"format\":1") && backup.has("\"bookId\":\"B-1\""));

        post("/api/books", "{\"section\":\"Art\",\"title\":\"Ways of Seeing\",\"author\":\"John Berger\",\"year\":1972}");
        Res restored = post("/api/restore", backup.body());
        assertEquals(200, restored.status(), restored.body());
        assertTrue(!get("/api/books").has("Ways of Seeing"), "back to the state of the backup");
        assertTrue(get("/api/books/B-1").has("\"available\":false"));

        assertEquals(400, post("/api/restore", "{\"app\":\"something-else\",\"format\":1}").status());
        assertEquals(400, post("/api/restore", backup.body().replace("\"memberId\":\"M-1\"", "\"memberId\":\"M-999\"")).status());
        assertEquals(400, post("/api/restore", "not json").status());
    }
}
