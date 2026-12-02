package edu.campus.library.web;

import edu.campus.library.App;
import edu.campus.library.infra.persistence.InMemoryRepositoryFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static edu.campus.library.TestFixtures.DAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Login, logout and protected endpoints over real HTTP. */
class AuthApiTest {
    private final HttpClient http = HttpClient.newHttpClient();
    private ApiServer server;

    @BeforeEach
    void start() {
        server = App.startWeb(new InMemoryRepositoryFactory(), DAY, 0,
                new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8), "memory", "secret-pass");
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    private HttpResponse<String> call(String method, String path, String body, String cookieToken, String bearer) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + path));
        if (body != null) {
            b.header("Content-Type", "application/json");
        }
        if (cookieToken != null) {
            b.header("Cookie", ApiServer.SESSION_COOKIE + "=" + cookieToken);
        }
        if (bearer != null) {
            b.header("Authorization", "Bearer " + bearer);
        }
        HttpRequest.BodyPublisher pub = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        return http.send(b.method(method, pub).build(), HttpResponse.BodyHandlers.ofString());
    }

    private String login() throws Exception {
        HttpResponse<String> r = call("POST", "/api/auth/login", "{\"username\":\"librarian\",\"password\":\"secret-pass\"}", null, null);
        assertEquals(200, r.statusCode());
        return r.body().replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void loginSetsAnHttpOnlyCookieAndMeReturnsTheUser() throws Exception {
        HttpResponse<String> bad = call("POST", "/api/auth/login", "{\"username\":\"librarian\",\"password\":\"nope\"}", null, null);
        assertEquals(401, bad.statusCode());
        assertTrue(bad.body().contains("Wrong username or password"));

        HttpResponse<String> ok = call("POST", "/api/auth/login", "{\"username\":\"Librarian\",\"password\":\"secret-pass\"}", null, null);
        assertEquals(200, ok.statusCode());
        String cookie = ok.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(cookie.startsWith(ApiServer.SESSION_COOKIE + "=") && cookie.contains("HttpOnly") && cookie.contains("SameSite=Strict"), cookie);

        String token = login();
        assertTrue(call("GET", "/api/auth/me", null, token, null).body().contains("\"username\":\"librarian\""));
        assertTrue(call("GET", "/api/auth/me", null, null, token).body().contains("\"username\":\"librarian\""), "bearer token also works");
        assertEquals(401, call("GET", "/api/auth/me", null, null, null).statusCode());

        assertEquals(204, call("POST", "/api/auth/logout", null, token, null).statusCode());
        assertEquals(401, call("GET", "/api/auth/me", null, token, null).statusCode());
    }

    @Test
    void apiNeedsLoginButHealthAndPagesStayOpen() throws Exception {
        HttpResponse<String> blocked = call("GET", "/api/books", null, null, null);
        assertEquals(401, blocked.statusCode());
        assertTrue(blocked.body().contains("Please log in"));
        assertEquals(401, call("POST", "/api/members", "{\"name\":\"X\",\"email\":\"x@y\",\"type\":\"STUDENT\"}", null, null).statusCode());
        assertEquals(401, call("GET", "/api/books", null, "forged-token", null).statusCode());

        assertEquals(200, call("GET", "/api/health", null, null, null).statusCode());
        assertEquals(200, call("GET", "/api/openapi.json", null, null, null).statusCode(), "the API description is public");
        assertEquals(200, call("GET", "/", null, null, null).statusCode());

        String token = login();
        assertEquals(200, call("GET", "/api/books", null, token, null).statusCode());
        assertEquals(201, call("POST", "/api/members", "{\"name\":\"New Reader\",\"email\":\"n@campus.edu\",\"type\":\"STUDENT\"}", token, null).statusCode());
    }

    private String loginAs(String user, String password) throws Exception {
        HttpResponse<String> r = call("POST", "/api/auth/login", "{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}", null, null);
        assertEquals(200, r.statusCode(), r.body());
        return r.body().replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void memberSignsUpAndIsKeptOutOfLibrarianPages() throws Exception {
        HttpResponse<String> wrong = call("POST", "/api/auth/signup",
                "{\"username\":\"aigerim\",\"password\":\"reading-rocks\",\"memberId\":\"M-1\",\"email\":\"someone@else.edu\"}", null, null);
        assertEquals(400, wrong.statusCode());
        HttpResponse<String> ok = call("POST", "/api/auth/signup",
                "{\"username\":\"aigerim\",\"password\":\"reading-rocks\",\"memberId\":\"M-1\",\"email\":\"aigerim@campus.edu\"}", null, null);
        assertEquals(201, ok.statusCode(), ok.body());
        assertTrue(ok.body().contains("\"role\":\"MEMBER\"") && !ok.body().contains("pbkdf2"), "the hash never leaves the server");
        assertEquals(409, call("POST", "/api/auth/signup",
                "{\"username\":\"aigerim2\",\"password\":\"reading-rocks\",\"memberId\":\"M-1\",\"email\":\"aigerim@campus.edu\"}", null, null).statusCode());

        String member = loginAs("aigerim", "reading-rocks");
        assertTrue(call("GET", "/api/auth/me", null, member, null).body().contains("\"memberId\":\"M-1\""));
        assertEquals(403, call("GET", "/api/books", null, member, null).statusCode());
        assertEquals(403, call("GET", "/api/accounts", null, member, null).statusCode());
        assertEquals(403, call("POST", "/api/clock/advance", "{\"days\":30}", member, null).statusCode());
    }

    @Test
    void passwordChangeKeepsYouSignedInButEndsOtherSessions() throws Exception {
        String first = login();
        String second = login();
        assertEquals(400, call("POST", "/api/auth/password", "{\"oldPassword\":\"nope\",\"newPassword\":\"brand-new-pass\"}", first, null).statusCode());
        HttpResponse<String> changed = call("POST", "/api/auth/password",
                "{\"oldPassword\":\"secret-pass\",\"newPassword\":\"brand-new-pass\"}", first, null);
        assertEquals(200, changed.statusCode(), changed.body());
        String fresh = changed.body().replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
        assertEquals(200, call("GET", "/api/books", null, fresh, null).statusCode());
        assertEquals(401, call("GET", "/api/books", null, second, null).statusCode(), "old sessions end");
        assertEquals(401, call("POST", "/api/auth/login", "{\"username\":\"librarian\",\"password\":\"secret-pass\"}", null, null).statusCode());
        assertEquals(401, call("POST", "/api/auth/password", "{\"oldPassword\":\"a\",\"newPassword\":\"bbbbbbbbbb\"}", null, null).statusCode());
    }

    @Test
    void librariansManageStaffAccounts() throws Exception {
        String token = login();
        HttpResponse<String> created = call("POST", "/api/accounts", "{\"username\":\"dana\",\"password\":\"desk-shift-2\"}", token, null);
        assertEquals(201, created.statusCode(), created.body());
        assertTrue(call("GET", "/api/accounts", null, token, null).body().contains("\"username\":\"dana\""));
        String dana = loginAs("dana", "desk-shift-2");
        assertEquals(200, call("GET", "/api/books", null, dana, null).statusCode());
        assertEquals(204, call("DELETE", "/api/accounts/dana", null, token, null).statusCode());
        assertEquals(401, call("GET", "/api/books", null, dana, null).statusCode(), "a removed account is signed out");
        assertEquals(409, call("DELETE", "/api/accounts/librarian", null, token, null).statusCode(), "the last librarian stays");
        assertEquals(404, call("DELETE", "/api/accounts/ghost", null, token, null).statusCode());
    }

    private String signUpAigerim() throws Exception {
        assertEquals(201, call("POST", "/api/auth/signup",
                "{\"username\":\"aigerim\",\"password\":\"reading-rocks\",\"memberId\":\"M-1\",\"email\":\"aigerim@campus.edu\"}", null, null).statusCode());
        return loginAs("aigerim", "reading-rocks");
    }

    @Test
    void membersSeeOnlyTheirOwnLoans() throws Exception {
        String librarian = login();
        call("POST", "/api/loans", "{\"memberId\":\"M-1\",\"bookId\":\"B-1\"}", librarian, null);
        call("POST", "/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-2\"}", librarian, null);
        String member = signUpAigerim();
        HttpResponse<String> me = call("GET", "/api/me", null, member, null);
        assertEquals(200, me.statusCode(), me.body());
        assertTrue(me.body().contains("\"name\":\"Aigerim Sadykova\"") && me.body().contains("\"bookId\":\"B-1\""));
        assertTrue(me.body().contains("\"notices\":[]"));
        assertTrue(!me.body().contains("\"bookId\":\"B-2\""), "another member's loan is not shown");
        HttpResponse<String> books = call("GET", "/api/me/books?available=false", null, member, null);
        assertTrue(books.body().contains("\"id\":\"B-2\""), "members can browse the catalogue");
        assertEquals(400, call("GET", "/api/me", null, librarian, null).statusCode(), "librarians have no member page");
        assertEquals(401, call("GET", "/api/me", null, null, null).statusCode());
    }

    @Test
    void membersReserveRenewAndQueueForThemselves() throws Exception {
        String librarian = login();
        String other = call("POST", "/api/loans", "{\"memberId\":\"M-2\",\"bookId\":\"B-2\"}", librarian, null).body()
                .replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        String member = signUpAigerim();

        HttpResponse<String> reserved = call("POST", "/api/me/reservations", "{\"bookId\":\"B-1\"}", member, null);
        assertEquals(201, reserved.statusCode(), reserved.body());
        assertTrue(reserved.body().contains("\"state\":\"RESERVED\"") && reserved.body().contains("\"memberId\":\"M-1\""));
        String mine = reserved.body().replaceAll(".*\"id\":\"(L-\\d+)\".*", "$1");
        assertEquals(200, call("POST", "/api/me/loans/" + mine + "/cancel", null, member, null).statusCode());
        assertEquals(404, call("POST", "/api/me/loans/" + other + "/renew", null, member, null).statusCode(), "not your loan");

        HttpResponse<String> queued = call("POST", "/api/me/holds", "{\"bookId\":\"B-2\"}", member, null);
        assertEquals(201, queued.statusCode(), queued.body());
        String hold = queued.body().replaceAll(".*\"id\":\"(H-\\d+)\".*", "$1");
        assertEquals(409, call("POST", "/api/me/holds", "{\"bookId\":\"B-3\"}", member, null).statusCode(), "B-3 is on the shelf");
        assertEquals(200, call("DELETE", "/api/me/holds/" + hold, null, member, null).statusCode());
        assertEquals(404, call("DELETE", "/api/me/holds/H-999", null, member, null).statusCode());
    }
}
