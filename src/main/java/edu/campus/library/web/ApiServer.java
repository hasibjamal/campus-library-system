package edu.campus.library.web;

import edu.campus.library.domain.catalog.Book;
import edu.campus.library.domain.catalog.CatalogEntry;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.member.MemberType;
import edu.campus.library.domain.room.Room;
import edu.campus.library.domain.room.RoomReservation;
import edu.campus.library.service.LibraryFacade;
import edu.campus.library.domain.account.Account;
import edu.campus.library.domain.settings.LibrarySettings;
import edu.campus.library.domain.settings.TypeRules;
import edu.campus.library.service.auth.AccountService;
import edu.campus.library.service.auth.AuthService;
import edu.campus.library.service.eligibility.LoanRefusedException;
import edu.campus.library.web.Dtos.ActiveInput;
import edu.campus.library.web.Dtos.AdvanceInput;
import edu.campus.library.web.Dtos.BookInput;
import edu.campus.library.web.Dtos.BookView;
import edu.campus.library.web.Dtos.ErrorView;
import edu.campus.library.web.Dtos.HoldInput;
import edu.campus.library.web.Dtos.HoldView;
import edu.campus.library.web.Dtos.NoticeView;
import edu.campus.library.web.Dtos.LoanInput;
import edu.campus.library.web.Dtos.LoginInput;
import edu.campus.library.web.Dtos.LoanView;
import edu.campus.library.web.Dtos.MemberInput;
import edu.campus.library.web.Dtos.MemberView;
import edu.campus.library.web.Dtos.PasswordInput;
import edu.campus.library.web.Dtos.PaymentInput;
import edu.campus.library.web.Dtos.SignUpInput;
import edu.campus.library.web.Dtos.ReservationInput;
import edu.campus.library.web.Dtos.ReservationView;
import edu.campus.library.web.Dtos.RulesInput;
import edu.campus.library.web.Dtos.SettingsInput;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import io.javalin.http.HttpResponseException;
import io.javalin.http.staticfiles.Location;

import java.io.StringReader;
import java.math.BigDecimal;
import edu.campus.library.domain.hold.Hold;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.locks.ReentrantLock;

/**
 * REST API and website. A thin web adapter over {@link LibraryFacade}: it only
 * translates HTTP and JSON; every rule stays in the service and domain layers.
 */
public class ApiServer {
    /** Shown by /api/health; keep in step with pom.xml. */
    public static final String VERSION = "1.2.0";
    private volatile String openApiJson;

    private final LibraryFacade library;
    private final String store;
    private final Javalin app;
    /** The services are not thread-safe; one request at a time is plenty for a campus desk. */
    private final ReentrantLock lock = new ReentrantLock();
    private final java.time.Instant startedAt = java.time.Instant.now();

    static final String SESSION_COOKIE = "LIBSESSION";

    /** Optional: null means no login is required (tests, console demos). */
    private final AuthService auth;
    /** Optional: stored accounts for sign-up, password change and staff accounts. */
    private final AccountService accounts;

    public ApiServer(LibraryFacade library, String store) {
        this(library, store, null, null);
    }

    public ApiServer(LibraryFacade library, String store, AuthService auth) {
        this(library, store, auth, null);
    }

    public ApiServer(LibraryFacade library, String store, AuthService auth, AccountService accounts) {
        this.library = library;
        this.store = store;
        this.auth = auth;
        this.accounts = accounts;
        this.app = Javalin.create(config -> {
            config.showJavalinBanner = false;
            config.staticFiles.add("/public", Location.CLASSPATH);
        });
        protect();
        routes();
        errors();
    }

    public ApiServer start(int port) {
        app.start(port);
        return this;
    }

    public int port() {
        return app.port();
    }

    public void stop() {
        app.stop();
    }

    // ------------------------------------------------------------------ routes

    private void routes() {
        get("/api/health", ctx -> {
            Map<String, Object> h = new LinkedHashMap<>();
            h.put("status", "ok");
            h.put("store", store);
            h.put("today", library.today().toString());
            h.put("version", VERSION);
            h.put("startedAt", startedAt.toString());
            h.put("uptimeSeconds", java.time.Duration.between(startedAt, java.time.Instant.now()).toSeconds());
            ctx.json(h);
        });

        get("/api/openapi.json", ctx -> ctx.contentType("application/json").result(openApi()));

        // login
        post("/api/auth/login", this::login);
        post("/api/auth/logout", ctx -> {
            if (auth != null) {
                auth.logout(token(ctx));
            }
            ctx.header("Set-Cookie", SESSION_COOKIE + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
            ctx.status(204);
        });
        get("/api/auth/me", ctx -> {
            if (auth == null) {
                ctx.json(Map.of("loginRequired", false));
                return;
            }
            AuthService.Principal who = auth.sessionFor(token(ctx)).orElseThrow(NotLoggedInException::new);
            ctx.json(principalView(who));
        });
        post("/api/auth/signup", ctx -> {
            SignUpInput in = body(ctx, SignUpInput.class);
            Account a = accountsOrFail().signUpMember(required(in.username(), "username"), required(in.password(), "password"),
                    required(in.memberId(), "memberId"), required(in.email(), "email"));
            ctx.status(201).json(accountView(a));
        });
        post("/api/auth/password", ctx -> {
            AuthService.Principal who = auth == null ? null : auth.sessionFor(token(ctx)).orElse(null);
            if (who == null) {
                throw new NotLoggedInException();
            }
            PasswordInput in = body(ctx, PasswordInput.class);
            accountsOrFail().changePassword(who.username(), in.oldPassword(), required(in.newPassword(), "newPassword"));
            auth.logoutEverywhere(who.username());
            String token = auth.login(who.username(), in.newPassword()).orElseThrow();
            ctx.header("Set-Cookie", SESSION_COOKIE + "=" + token + "; Path=/; HttpOnly; SameSite=Strict; Max-Age="
                    + auth.sessionLifetimeSeconds());
            ctx.json(Map.of("changed", true, "token", token));
        });

        // member self-service: everything a member account may see is under /api/me
        get("/api/me", ctx -> {
            String memberId = myMemberId(ctx);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("member", memberView(library.member(memberId)));
            out.put("loans", library.loans().stream().filter(l -> l.memberId().equals(memberId))
                    .sorted(Comparator.comparing(Loan::createdOn).reversed()).map(this::loanView).toList());
            out.put("holds", library.waitlistOf(memberId).stream().map(this::holdView).toList());
            out.put("notices", library.noticesFor(memberId).stream().map(NoticeView::of).toList());
            out.put("today", library.today().toString());
            ctx.json(out);
        });
        get("/api/me/books", ctx -> {
            myMemberId(ctx);
            listBooks(ctx);
        });
        post("/api/me/reservations", ctx -> {
            String bookId = required(body(ctx, HoldInput.class).bookId(), "bookId");
            ctx.status(201).json(loanView(library.reserveBook(myMemberId(ctx), bookId)));
        });
        post("/api/me/loans/{id}/renew", ctx -> ctx.json(loanView(library.renew(myLoan(ctx).id()))));
        post("/api/me/loans/{id}/cancel", ctx -> ctx.json(loanView(library.cancelReservation(myLoan(ctx).id()))));
        post("/api/me/holds", ctx -> {
            String bookId = required(body(ctx, HoldInput.class).bookId(), "bookId");
            ctx.status(201).json(holdView(library.joinWaitlist(myMemberId(ctx), bookId)));
        });
        delete("/api/me/holds/{id}", ctx -> {
            String memberId = myMemberId(ctx);
            boolean mine = library.waitlistOf(memberId).stream().anyMatch(h -> h.id().equals(ctx.pathParam("id")));
            if (!mine) {
                throw new NoSuchElementException("You have no waitlist entry " + ctx.pathParam("id"));
            }
            ctx.json(holdView(library.leaveWaitlist(ctx.pathParam("id"))));
        });

        // staff accounts (librarians only, see protect())
        get("/api/accounts", ctx -> ctx.json(accountsOrFail().all().stream().map(ApiServer::accountView).toList()));
        post("/api/accounts", ctx -> {
            LoginInput in = body(ctx, LoginInput.class);
            Account a = accountsOrFail().createLibrarian(required(in.username(), "username"), required(in.password(), "password"));
            ctx.status(201).json(accountView(a));
        });
        delete("/api/accounts/{username}", ctx -> {
            accountsOrFail().remove(ctx.pathParam("username"));
            auth.logoutEverywhere(ctx.pathParam("username"));
            ctx.status(204);
        });

        get("/api/stats", this::stats);
        get("/api/reports", ctx -> ctx.json(library.report(Integer.parseInt(orDefault(ctx.queryParam("months"), "6")))));
        get("/api/stats/popular", ctx -> {
            int limit = Integer.parseInt(orDefault(ctx.queryParam("limit"), "5"));
            Map<String, Long> times = library.loans().stream()
                    .filter(l -> !l.stateName().equals("CANCELLED"))
                    .collect(java.util.stream.Collectors.groupingBy(Loan::bookId, java.util.stream.Collectors.counting()));
            ctx.json(times.entrySet().stream()
                    .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .limit(Math.max(1, limit))
                    .map(en -> Map.of("bookId", en.getKey(), "title", titleOf(en.getKey()), "loans", en.getValue()))
                    .toList());
        });
        get("/api/stats/sections", ctx -> {
            Map<String, long[]> counts = new java.util.TreeMap<>();
            for (CatalogEntry e : library.catalogueEntries()) {
                String top = e.sectionPath().isEmpty() ? "(root)" : e.sectionPath().split("/")[0];
                long[] c = counts.computeIfAbsent(top, k -> new long[2]);
                c[0]++;
                if (library.isAvailable(e.book().id())) {
                    c[1]++;
                }
            }
            ctx.json(counts.entrySet().stream()
                    .map(en -> {
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("section", en.getKey());
                        row.put("books", en.getValue()[0]);
                        row.put("available", en.getValue()[1]);
                        return row;
                    })
                    .toList());
        });

        // catalogue (CRUD on books)
        get("/api/books", this::listBooks);
        get("/api/books/{id}", ctx -> ctx.json(bookView(ctx.pathParam("id"))));
        post("/api/books", this::createBook);
        get("/api/books/isbn/{isbn}", ctx -> ctx.json(bookView(library.findByIsbn(ctx.pathParam("isbn"))
                .orElseThrow(() -> new NoSuchElementException("No book with ISBN " + ctx.pathParam("isbn"))).id())));
        put("/api/books/{id}", this::updateBook);
        delete("/api/books/{id}", ctx -> {
            library.deleteBook(ctx.pathParam("id"));
            ctx.status(204);
        });
        post("/api/books/import", ctx -> ctx.json(library.importBooks(
                orDefault(ctx.queryParam("format"), "csv"), new StringReader(ctx.body()))));
        get("/api/catalogue/tree", ctx -> ctx.contentType("text/plain; charset=utf-8").result(library.catalogueTree()));
        get("/api/catalogue/authors", ctx -> ctx.json(library.authorIndex()));

        // exports for spreadsheets
        get("/api/export/books.csv", ctx -> csv(ctx, "books.csv",
                List.of("id", "title", "author", "year", "section", "available"),
                library.catalogueEntries().stream().map(e -> List.<Object>of(e.book().id(), e.book().title(),
                        e.book().author(), e.book().year(), e.sectionPath(), library.isAvailable(e.book().id()))).toList()));
        get("/api/export/loans.csv", ctx -> csv(ctx, "loans.csv",
                List.of("id", "book", "member", "state", "created", "due", "returned", "fine"),
                library.loans().stream().map(this::loanView).map(l -> List.<Object>of(l.id(), l.bookTitle(),
                        l.memberName(), l.state(), l.createdOn(), orDefault(l.dueDate(), ""),
                        orDefault(l.returnedOn(), ""), l.fine())).toList()));

        // members (CRUD)
        get("/api/members", ctx -> {
            String q = ctx.queryParam("q");
            String needle = q == null ? "" : q.toLowerCase(Locale.ROOT).trim();
            String type = ctx.queryParam("type");
            ctx.json(library.members().stream()
                    .filter(m -> needle.isEmpty() || (m.name() + " " + m.email() + " " + m.id()).toLowerCase(Locale.ROOT).contains(needle))
                    .filter(m -> type == null || m.type().name().equalsIgnoreCase(type))
                    .map(this::memberView)
                    .toList());
        });
        get("/api/members/{id}", ctx -> ctx.json(memberView(library.member(ctx.pathParam("id")))));
        get("/api/members/{id}/loans", ctx -> {
            String id = library.member(ctx.pathParam("id")).id();
            ctx.json(library.loans().stream()
                    .filter(l -> l.memberId().equals(id))
                    .sorted(Comparator.comparing(Loan::createdOn).reversed())
                    .map(this::loanView)
                    .toList());
        });
        post("/api/members", this::createMember);
        put("/api/members/{id}", ctx -> {
            MemberInput in = body(ctx, MemberInput.class);
            ctx.json(memberView(library.updateMember(ctx.pathParam("id"), in.name(), in.email())));
        });
        put("/api/members/{id}/active", ctx -> {
            ActiveInput in = body(ctx, ActiveInput.class);
            ctx.json(memberView(library.setMemberActive(ctx.pathParam("id"), required(in.active(), "active"))));
        });
        delete("/api/members/{id}", ctx -> {
            library.deleteMember(ctx.pathParam("id"));
            ctx.status(204);
        });
        post("/api/members/{id}/payments", ctx -> {
            PaymentInput in = body(ctx, PaymentInput.class);
            BigDecimal paid = library.payFine(ctx.pathParam("id"), new BigDecimal(required(in.amount(), "amount")));
            ctx.json(Map.of("paid", paid.toPlainString(), "member", memberView(library.member(ctx.pathParam("id")))));
        });

        // loans (create, read, update through state transitions)
        get("/api/loans", this::listLoans);
        get("/api/loans/due", ctx -> {
            int days = Integer.parseInt(orDefault(ctx.queryParam("days"), "3"));
            LocalDate limit = library.today().plusDays(Math.max(0, days));
            ctx.json(library.loans().stream()
                    .filter(l -> l.stateName().equals("OVERDUE")
                            || (l.stateName().equals("BORROWED") && l.dueDate() != null && !l.dueDate().isAfter(limit)))
                    .sorted(Comparator.comparing(Loan::dueDate))
                    .map(this::loanView)
                    .toList());
        });
        get("/api/loans/{id}", ctx -> ctx.json(loanView(library.loan(ctx.pathParam("id")))));
        post("/api/loans", this::createLoan);
        post("/api/loans/{id}/pickup", ctx -> ctx.json(loanView(library.pickUp(ctx.pathParam("id")))));
        post("/api/loans/{id}/renew", ctx -> ctx.json(loanView(library.renew(ctx.pathParam("id")))));
        post("/api/loans/{id}/return", ctx -> ctx.json(loanView(library.returnBook(ctx.pathParam("id")))));
        post("/api/loans/{id}/cancel", ctx -> ctx.json(loanView(library.cancelReservation(ctx.pathParam("id")))));
        post("/api/loans/overdue-scan", ctx -> ctx.json(library.scanOverdue().stream().map(this::loanView).toList()));

        // full backup and restore (librarians only)
        get("/api/backup", ctx -> {
            ctx.header("Content-Disposition", "attachment; filename=\"campus-library-backup-" + library.today() + ".json\"");
            ctx.json(BackupJson.of(library.backup()));
        });
        post("/api/restore", ctx -> {
            library.restore(body(ctx, BackupJson.class).toBackup());
            ctx.json(Map.of("restored", true, "books", library.catalogueEntries().size(),
                    "members", library.members().size(), "loans", library.loans().size()));
        });

        // lending rules (librarians only)
        get("/api/settings", ctx -> ctx.json(settingsView(library.settings())));
        put("/api/settings", ctx -> {
            SettingsInput in = body(ctx, SettingsInput.class);
            ctx.json(settingsView(library.updateSettings(new LibrarySettings(
                    rules(in.student(), "student"), rules(in.staff(), "staff"), required(in.fineLimit(), "fineLimit")))));
        });
        post("/api/settings/reset", ctx -> ctx.json(settingsView(library.resetSettings())));

        // notices sent to members (overdue reminders, "your book is ready")
        get("/api/notices", ctx -> {
            String memberId = ctx.queryParam("memberId");
            String channel = ctx.queryParam("channel");
            ctx.json((memberId == null ? library.notices() : library.noticesFor(memberId)).stream()
                    .filter(n -> channel == null || n.channel().equalsIgnoreCase(channel))
                    .map(NoticeView::of)
                    .toList());
        });

        // waitlist (holds on books that are out)
        get("/api/holds", ctx -> {
            String bookId = ctx.queryParam("bookId");
            String memberId = ctx.queryParam("memberId");
            List<Hold> list = bookId != null ? library.waitlistFor(bookId)
                    : memberId != null ? library.waitlistOf(memberId)
                    : library.allHolds();
            ctx.json(list.stream().map(this::holdView).toList());
        });
        post("/api/holds", ctx -> {
            HoldInput in = body(ctx, HoldInput.class);
            Hold h = library.joinWaitlist(required(in.memberId(), "memberId"), required(in.bookId(), "bookId"));
            ctx.status(201).json(holdView(h));
        });
        delete("/api/holds/{id}", ctx -> ctx.json(holdView(library.leaveWaitlist(ctx.pathParam("id")))));

        // rooms and reservations (create, read, delete, undo)
        get("/api/rooms", ctx -> ctx.json(library.rooms()));
        get("/api/reservations", ctx -> {
            String from = ctx.queryParam("from");
            if (from != null) {
                LocalDate start = date(from);
                LocalDate end = date(orDefault(ctx.queryParam("to"), start.plusDays(6).toString()));
                ctx.json(library.reservationsBetween(start, end).stream().map(this::reservationView).toList());
                return;
            }
            LocalDate day = date(orDefault(ctx.queryParam("date"), library.today().toString()));
            ctx.json(library.reservationsOn(day).stream().map(this::reservationView).toList());
        });
        post("/api/reservations", this::createReservation);
        delete("/api/reservations/{id}", ctx -> {
            library.cancelRoom(ctx.pathParam("id"));
            ctx.status(204);
        });
        post("/api/undo", ctx -> ctx.json(Map.of("undone", library.undo().orElse(""))));
        get("/api/undo", ctx -> ctx.json(library.undoHistory()));

        // activity and simulated clock
        get("/api/activity", ctx -> ctx.json(filteredActivity(ctx)));
        get("/api/export/activity.csv", ctx -> csv(ctx, "activity.csv", List.of("date", "type", "details"),
                filteredActivity(ctx).stream().map(line -> {
                    String[] p = line.split(" ", 3);
                    return List.<Object>of(p[0], p.length > 1 ? p[1] : "", p.length > 2 ? p[2] : "");
                }).toList()));
        get("/api/clock", ctx -> ctx.json(Map.of("today", library.today().toString())));
        post("/api/clock/advance", ctx -> {
            AdvanceInput in = body(ctx, AdvanceInput.class);
            library.advanceDays(required(in.days(), "days"));
            ctx.json(Map.of("today", library.today().toString()));
        });
    }

    /** With login switched on, every API call except login and health needs a valid session. */
    private void protect() {
        app.before("/api/*", ctx -> {
            if (auth == null || ctx.path().startsWith("/api/auth/") || ctx.path().equals("/api/health")
                    || ctx.path().equals("/api/openapi.json")) {
                return;
            }
            AuthService.Principal who = auth.sessionFor(token(ctx)).orElseThrow(NotLoggedInException::new);
            ctx.attribute("who", who);
            if (!who.isLibrarian() && !ctx.path().startsWith("/api/me")) {
                throw new SecurityException("This part of the library is for librarians");
            }
        });
    }

    /** The member behind a member session; librarians and servers without login have none. */
    private static String myMemberId(Context ctx) {
        AuthService.Principal who = ctx.attribute("who");
        if (who == null) {
            throw new NotLoggedInException("Sign in with a member account to see your own loans");
        }
        if (who.memberId() == null) {
            throw new IllegalArgumentException("This is a librarian account; /api/me is for member accounts");
        }
        return who.memberId();
    }

    /** A loan of the signed-in member; someone else's loan is reported as not found. */
    private Loan myLoan(Context ctx) {
        String memberId = myMemberId(ctx);
        Loan l = library.loan(ctx.pathParam("id"));
        if (!l.memberId().equals(memberId)) {
            throw new NoSuchElementException("You have no loan " + ctx.pathParam("id"));
        }
        return l;
    }

    private static TypeRules rules(RulesInput in, String who) {
        if (in == null) {
            throw new IllegalArgumentException("Missing field: " + who);
        }
        return new TypeRules(required(in.loanDays(), who + ".loanDays"), required(in.maxLoans(), who + ".maxLoans"),
                required(in.finePerDay(), who + ".finePerDay"), required(in.graceDays(), who + ".graceDays"),
                required(in.fineCap(), who + ".fineCap"));
    }

    private static Map<String, Object> rulesView(TypeRules r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("loanDays", r.loanDays());
        m.put("maxLoans", r.maxLoans());
        m.put("finePerDay", r.finePerDay().toPlainString());
        m.put("graceDays", r.graceDays());
        m.put("fineCap", r.fineCap().toPlainString());
        return m;
    }

    private static Map<String, Object> settingsView(LibrarySettings s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("student", rulesView(s.student()));
        m.put("staff", rulesView(s.staff()));
        m.put("fineLimit", s.fineLimit().toPlainString());
        return m;
    }

    /** Activity lines ("date TYPE details"), filtered by ?type=, ?q= and a ?from=/?to= date range. */
    private List<String> filteredActivity(Context ctx) {
        String type = ctx.queryParam("type");
        String q = ctx.queryParam("q");
        String needle = q == null ? "" : q.toLowerCase(Locale.ROOT).trim();
        LocalDate from = ctx.queryParam("from") == null ? null : date(ctx.queryParam("from"));
        LocalDate to = ctx.queryParam("to") == null ? null : date(ctx.queryParam("to"));
        return library.activity().stream().filter(line -> {
            String[] p = line.split(" ", 3);
            if (type != null && !type.isBlank() && (p.length < 2 || !p[1].equalsIgnoreCase(type))) {
                return false;
            }
            if (!needle.isEmpty() && !line.toLowerCase(Locale.ROOT).contains(needle)) {
                return false;
            }
            if (from != null || to != null) {
                LocalDate day;
                try {
                    day = LocalDate.parse(p[0]);
                } catch (java.time.format.DateTimeParseException e) {
                    return false;
                }
                return (from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to));
            }
            return true;
        }).toList();
    }

    private AccountService accountsOrFail() {
        if (accounts == null) {
            throw new IllegalStateException("Accounts are switched off on this server (started with --no-login)");
        }
        return accounts;
    }

    private static Map<String, Object> accountView(Account a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("username", a.username());
        m.put("role", a.role().name());
        m.put("memberId", a.memberId());
        m.put("createdOn", a.createdOn().toString());
        return m;
    }

    private static Map<String, Object> principalView(AuthService.Principal who) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("loginRequired", true);
        m.put("username", who.username());
        m.put("role", who.role().name());
        m.put("memberId", who.memberId());
        return m;
    }

    private void login(Context ctx) {
        if (auth == null) {
            ctx.json(Map.of("loginRequired", false));
            return;
        }
        LoginInput in = body(ctx, LoginInput.class);
        String token = auth.login(in.username(), in.password())
                .orElseThrow(() -> new NotLoggedInException("Wrong username or password"));
        ctx.header("Set-Cookie", SESSION_COOKIE + "=" + token + "; Path=/; HttpOnly; SameSite=Strict; Max-Age="
                + auth.sessionLifetimeSeconds());
        Map<String, Object> out = principalView(auth.sessionFor(token).orElseThrow());
        out.put("token", token);
        ctx.json(out);
    }

    /** The session token from the cookie, or from an "Authorization: Bearer ..." header for API clients. */
    private static String token(Context ctx) {
        String header = ctx.header("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        return ctx.cookie(SESSION_COOKIE);
    }

    /** Thrown when a request needs a logged-in librarian; answered with 401. */
    static final class NotLoggedInException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        NotLoggedInException() {
            this("Please log in");
        }

        NotLoggedInException(String message) {
            super(message);
        }
    }

    /** Numbers for the dashboard. */
    private void stats(Context ctx) {
        LocalDate today = library.today();
        List<Loan> all = library.loans();
        long books = library.catalogueEntries().size();
        long onLoan = library.catalogueEntries().stream().filter(e -> !library.isAvailable(e.book().id())).count();
        BigDecimal owed = library.members().stream().map(Member::fineBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("today", today.toString());
        out.put("books", books);
        out.put("available", books - onLoan);
        out.put("members", library.members().size());
        out.put("borrowed", all.stream().filter(l -> l.stateName().equals("BORROWED")).count());
        out.put("reserved", all.stream().filter(l -> l.stateName().equals("RESERVED")).count());
        out.put("overdue", all.stream().filter(l -> l.stateName().equals("OVERDUE")
                || (l.stateName().equals("BORROWED") && l.daysLate(today) > 0)).count());
        out.put("dueSoon", all.stream().filter(l -> l.stateName().equals("BORROWED") && l.dueDate() != null
                && l.daysLate(today) == 0 && !l.dueDate().isAfter(today.plusDays(3))).count());
        out.put("finesOwed", owed.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        out.put("roomBookingsToday", library.reservationsOn(today).size());
        out.put("rooms", library.rooms().size());
        ctx.json(out);
    }

    private void listBooks(Context ctx) {
        String q = ctx.queryParam("q");
        String needle = q == null ? "" : q.toLowerCase(Locale.ROOT).trim();
        String digits = needle.replaceAll("[\\s-]", "");
        String available = ctx.queryParam("available");
        List<BookView> books = library.catalogueEntries().stream()
                .filter(e -> needle.isEmpty()
                        || e.book().title().toLowerCase(Locale.ROOT).contains(needle)
                        || e.book().author().toLowerCase(Locale.ROOT).contains(needle)
                        || e.sectionPath().toLowerCase(Locale.ROOT).contains(needle)
                        || (digits.length() >= 4 && e.book().isbn().toLowerCase(Locale.ROOT).contains(digits)))
                .map(e -> BookView.of(e, library.copiesFree(e.book().id()), library.waitlistFor(e.book().id()).size()))
                .filter(v -> available == null || v.available() == Boolean.parseBoolean(available))
                .toList();
        String sort = ctx.queryParam("sort");
        if (sort != null) {
            Comparator<BookView> order = switch (sort) {
                case "title" -> Comparator.comparing((BookView v) -> v.title().toLowerCase(Locale.ROOT));
                case "author" -> Comparator.comparing((BookView v) -> v.author().toLowerCase(Locale.ROOT));
                case "year" -> Comparator.comparingInt(BookView::year);
                case "id" -> Comparator.comparingLong((BookView v) -> idNumber(v.id()));
                default -> throw new IllegalArgumentException("sort must be id, title, author or year");
            };
            if ("desc".equalsIgnoreCase(ctx.queryParam("order"))) {
                order = order.reversed();
            }
            books = books.stream().sorted(order).toList();
        }
        ctx.json(books);
    }

    /** Numeric part of ids like B-12, so B-2 sorts before B-10. */
    private static long idNumber(String id) {
        try {
            return Long.parseLong(id.substring(id.lastIndexOf('-') + 1));
        } catch (NumberFormatException e) {
            return Long.MAX_VALUE;
        }
    }

    private void createBook(Context ctx) {
        BookInput in = body(ctx, BookInput.class);
        Book b = library.addBook(required(in.section(), "section"), in.title(), in.author(), required(in.year(), "year"),
                in.description(), in.coverUrl(), in.isbn(), in.copies() == null ? 1 : in.copies());
        ctx.status(201).json(bookView(b.id()));
    }

    private void updateBook(Context ctx) {
        BookInput in = body(ctx, BookInput.class);
        Book b = library.updateBook(ctx.pathParam("id"), in.title(), in.author(), required(in.year(), "year"));
        if (in.isbn() != null || in.copies() != null) {
            library.setBookStock(b.id(), in.isbn() != null ? in.isbn() : b.isbn(),
                    in.copies() != null ? in.copies() : b.copies());
        }
        if (in.description() != null || in.coverUrl() != null) {
            library.setBookDetails(b.id(), in.description() != null ? in.description() : b.description(),
                    in.coverUrl() != null ? in.coverUrl() : b.coverUrl());
        }
        ctx.json(bookView(ctx.pathParam("id")));
    }

    private void createMember(Context ctx) {
        MemberInput in = body(ctx, MemberInput.class);
        MemberType type;
        try {
            type = MemberType.valueOf(required(in.type(), "type").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("type must be STUDENT or STAFF");
        }
        Member m = library.registerMember(in.name(), in.email(), type);
        ctx.status(201).json(memberView(m));
    }

    private void listLoans(Context ctx) {
        String memberId = ctx.queryParam("memberId");
        String state = ctx.queryParam("state");
        ctx.json(library.loans().stream()
                .filter(l -> memberId == null || l.memberId().equals(memberId))
                .filter(l -> state == null || l.stateName().equalsIgnoreCase(state))
                .sorted(Comparator.comparing(Loan::createdOn).reversed().thenComparing(Loan::id, Comparator.reverseOrder()))
                .map(this::loanView)
                .toList());
    }

    private void createLoan(Context ctx) {
        LoanInput in = body(ctx, LoanInput.class);
        String memberId = required(in.memberId(), "memberId");
        String bookId = required(in.bookId(), "bookId");
        Loan loan = Boolean.TRUE.equals(in.reserveOnly())
                ? library.reserveBook(memberId, bookId)
                : library.borrow(memberId, bookId);
        ctx.status(201).json(loanView(loan));
    }

    private void createReservation(Context ctx) {
        ReservationInput in = body(ctx, ReservationInput.class);
        RoomReservation r = library.reserveRoom(required(in.memberId(), "memberId"), required(in.roomId(), "roomId"),
                in.date() == null || in.date().isBlank() ? library.today() : date(in.date()),
                required(in.from(), "from"), required(in.to(), "to"), orDefault(in.purpose(), "study"));
        ctx.status(201).json(reservationView(r));
    }

    /** The OpenAPI description shipped in the jar, with the running version filled in. */
    private String openApi() {
        if (openApiJson == null) {
            try (java.io.InputStream in = ApiServer.class.getResourceAsStream("/openapi.json")) {
                if (in == null) {
                    throw new NoSuchElementException("openapi.json is missing from the build");
                }
                String text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                openApiJson = text.replaceFirst("\"version\": \"[^\"]*\"", "\"version\": \"" + VERSION + "\"");
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        return openApiJson;
    }

    // ------------------------------------------------------------------ views

    private BookView bookView(String bookId) {
        CatalogEntry entry = library.catalogueEntries().stream()
                .filter(e -> e.book().id().equals(bookId))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("No book " + bookId));
        return BookView.of(entry, library.copiesFree(bookId), library.waitlistFor(bookId).size());
    }

    private String titleOf(String bookId) {
        return library.catalogueEntries().stream()
                .filter(e -> e.book().id().equals(bookId))
                .map(e -> e.book().title())
                .findFirst().orElse("(deleted book)");
    }

    private MemberView memberView(Member m) {
        int active = (int) library.loans().stream().filter(l -> l.memberId().equals(m.id()) && l.holdsBook()).count();
        return MemberView.of(m, active);
    }

    private LoanView loanView(Loan l) {
        String title = library.catalogueEntries().stream()
                .filter(e -> e.book().id().equals(l.bookId()))
                .map(e -> e.book().title())
                .findFirst().orElse("(deleted book)");
        String name;
        try {
            name = library.member(l.memberId()).name();
        } catch (NoSuchElementException e) {
            name = "(deleted member)";
        }
        return LoanView.of(l, title, name, library.today());
    }

    private HoldView holdView(Hold h) {
        String name;
        try {
            name = library.member(h.memberId()).name();
        } catch (NoSuchElementException e) {
            name = "(deleted member)";
        }
        return new HoldView(h.id(), h.bookId(), titleOf(h.bookId()), h.memberId(), name,
                h.joinedOn().toString(), h.status().name(),
                h.readyOn() == null ? null : h.readyOn().toString(),
                h.status().isOpen() ? library.waitlistPosition(h) : 0);
    }

    private ReservationView reservationView(RoomReservation r) {
        String roomName = library.rooms().stream()
                .filter(room -> room.id().equals(r.roomId()))
                .map(Room::name)
                .findFirst().orElse(r.roomId());
        return ReservationView.of(r, roomName);
    }

    // ------------------------------------------------------------------ errors

    private void errors() {
        app.exception(NoSuchElementException.class, (e, ctx) -> error(ctx, 404, e.getMessage()));
        app.exception(SecurityException.class, (e, ctx) -> error(ctx, 403, e.getMessage()));
        app.exception(NotLoggedInException.class, (e, ctx) -> error(ctx, 401, e.getMessage()));
        app.exception(LoanRefusedException.class, (e, ctx) -> error(ctx, 409, e.getMessage()));
        app.exception(IllegalStateException.class, (e, ctx) -> error(ctx, 409, e.getMessage()));
        app.exception(IllegalArgumentException.class, (e, ctx) -> error(ctx, 400, e.getMessage()));
        app.exception(DateTimeParseException.class, (e, ctx) -> error(ctx, 400, "Dates must look like 2026-12-01"));
        app.exception(HttpResponseException.class, (e, ctx) -> error(ctx, e.getStatus(), e.getMessage()));
        app.exception(Exception.class, (e, ctx) -> error(ctx, 500, "Unexpected error: " + e.getMessage()));
    }

    private static void error(Context ctx, int status, String message) {
        ctx.status(status).json(new ErrorView(status, message == null ? "error" : message));
    }

    // ------------------------------------------------------------------ helpers

    private void get(String path, Handler h) {
        app.get(path, locked(h));
    }

    private void post(String path, Handler h) {
        app.post(path, locked(h));
    }

    private void put(String path, Handler h) {
        app.put(path, locked(h));
    }

    private void delete(String path, Handler h) {
        app.delete(path, locked(h));
    }

    private Handler locked(Handler h) {
        return ctx -> {
            lock.lock();
            try {
                h.handle(ctx);
            } finally {
                lock.unlock();
            }
        };
    }

    /** Parses the JSON body; anything unreadable is the client's mistake (400), not a server error. */
    private static <T> T body(Context ctx, Class<T> type) {
        T value;
        try {
            value = ctx.bodyAsClass(type);
        } catch (Exception e) {   // Jackson may throw checked exceptions through Kotlin code
            throw new IllegalArgumentException("Request body is not valid JSON for " + type.getSimpleName());
        }
        if (value == null) {
            throw new IllegalArgumentException("Request body is required");
        }
        return value;
    }

    private static <T> T required(T value, String field) {
        if (value == null || (value instanceof String s && s.isBlank())) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }

    /** Sends rows as a CSV download. */
    private static void csv(Context ctx, String fileName, List<String> header, List<List<Object>> rows) {
        ctx.header("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        ctx.contentType("text/csv; charset=utf-8").result(Csv.write(header, rows));
    }

    private static String orDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static LocalDate date(String s) {
        return LocalDate.parse(s.trim());
    }
}
