package edu.campus.library;

import edu.campus.library.domain.Repository;
import edu.campus.library.domain.catalog.CatalogRepository;
import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.room.Room;
import edu.campus.library.domain.room.RoomReservation;
import edu.campus.library.infra.notification.EmailChannel;
import edu.campus.library.infra.notification.SmsChannel;
import edu.campus.library.infra.notification.vendor.QuickMailClient;
import edu.campus.library.infra.persistence.DemoData;
import edu.campus.library.infra.persistence.FileRepositoryFactory;
import edu.campus.library.infra.persistence.InMemoryRepositoryFactory;
import edu.campus.library.infra.persistence.RepositoryFactory;
import edu.campus.library.infra.persistence.sqlite.SqliteRepositoryFactory;
import edu.campus.library.service.AccessControlledRoomBooking;
import edu.campus.library.service.ActivityLog;
import edu.campus.library.service.CatalogService;
import edu.campus.library.service.FinePolicy;
import edu.campus.library.service.IdGenerator;
import edu.campus.library.service.LibraryFacade;
import edu.campus.library.service.LoanEvents;
import edu.campus.library.service.LoanService;
import edu.campus.library.service.MemberService;
import edu.campus.library.service.NotificationChannel;
import edu.campus.library.service.OverdueNoticeListener;
import edu.campus.library.service.RoomBooking;
import edu.campus.library.service.RoomBookingService;
import edu.campus.library.service.SimulatedDate;
import edu.campus.library.service.command.CommandHistory;
import edu.campus.library.service.eligibility.ActiveMemberCheck;
import edu.campus.library.service.eligibility.BookAvailableCheck;
import edu.campus.library.service.eligibility.EligibilityCheck;
import edu.campus.library.service.eligibility.HoldCheck;
import edu.campus.library.service.HoldService;
import edu.campus.library.service.SettingsService;
import edu.campus.library.service.BackupService;
import edu.campus.library.domain.account.Account;
import edu.campus.library.domain.settings.LibrarySettings;
import edu.campus.library.service.eligibility.LoanLimitCheck;
import edu.campus.library.service.eligibility.UnpaidFinesCheck;
import edu.campus.library.service.importing.CsvBookImporter;
import edu.campus.library.service.importing.TsvBookImporter;
import edu.campus.library.ui.ConsoleMenu;
import edu.campus.library.web.ApiServer;
import edu.campus.library.service.auth.AccountService;
import edu.campus.library.service.notice.LoggedChannel;
import edu.campus.library.service.notice.NoticeLog;
import edu.campus.library.service.auth.AuthService;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

/**
 * Composition root (L14). The only place that knows concrete classes and
 * wires them together. No Singletons, no service locator.
 *
 * Run: mvn -q compile exec:java                      (console, in-memory store)
 *      mvn -q compile exec:java -Dexec.args=--store=file (console, file store)
 *      mvn -q compile exec:java -Dexec.args=--web        (website + REST API, SQLite)
 */
public final class App {
    private App() {
    }

    public static void main(String[] args) {
        List<String> options = List.of(args);
        Config config = Config.load();   // .env file and environment variables; options below win
        boolean web = options.contains("--web");
        String store = option(options, "--store=", config.get("LIBRARY_STORE", web ? "sqlite" : "memory"));
        Path dataDir = Path.of(config.get("LIBRARY_DATA_DIR", "data"));
        RepositoryFactory factory = switch (store) {
            case "sqlite" -> new SqliteRepositoryFactory(dataDir.resolve("library.db"));
            case "file" -> new FileRepositoryFactory(dataDir);
            case "memory" -> new InMemoryRepositoryFactory();
            default -> throw new IllegalArgumentException("--store must be memory, file or sqlite");
        };
        System.out.println("Store: " + store);
        if (web) {
            int port = Integer.parseInt(option(options, "--port=", String.valueOf(config.port("LIBRARY_PORT", 7070))));
            ApiServer server;
            if (options.contains("--no-login")) {
                server = startWeb(factory, LocalDate.now(), port, System.out, store);
                System.out.println("Login is switched off (--no-login).");
            } else {
                String password = config.get("LIBRARY_PASSWORD", "library123");
                server = startWeb(factory, LocalDate.now(), port, System.out, store, password);
                System.out.println("Log in as: librarian  (first start: password from LIBRARY_PASSWORD in .env, default library123)");
            }
            System.out.println("Website running: http://localhost:" + server.port() + "  (Ctrl+C to stop)");
            return;
        }
        LibraryFacade library = build(factory, LocalDate.now(), System.out);
        new ConsoleMenu(library, System.in, System.out).run();
    }

    /** Wires the system and starts the website and REST API without login. Port 0 picks a free port (tests). */
    public static ApiServer startWeb(RepositoryFactory factory, LocalDate startDate, int port,
                                     PrintStream out, String storeLabel) {
        return new ApiServer(build(factory, startDate, out), storeLabel).start(port);
    }

    /**
     * Same, with sign-in. Accounts are stored with the rest of the data; on a new database the
     * account "librarian" is created with the given password.
     */
    public static ApiServer startWeb(RepositoryFactory factory, LocalDate startDate, int port,
                                     PrintStream out, String storeLabel, String librarianPassword) {
        LibraryFacade library = build(factory, startDate, out);
        AccountService accounts = library.accounts();
        accounts.ensureLibrarian("librarian", librarianPassword);
        AuthService auth = new AuthService(accounts, java.time.Duration.ofHours(8), java.time.Clock.systemUTC());
        return new ApiServer(library, storeLabel, auth, accounts).start(port);
    }

    private static String option(List<String> options, String prefix, String fallback) {
        return options.stream().filter(o -> o.startsWith(prefix))
                .map(o -> o.substring(prefix.length())).findFirst().orElse(fallback);
    }

    /** Builds the whole object graph. Public so a smoke test can wire the real system. */
    public static LibraryFacade build(RepositoryFactory factory, LocalDate startDate, PrintStream out) {
        // persistence (Abstract Factory chooses the family)
        Repository<Member> members = factory.members();
        Repository<Loan> loans = factory.loans();
        Repository<Room> rooms = factory.rooms();
        Repository<RoomReservation> reservations = factory.roomReservations();
        CatalogRepository catalog = factory.catalog();
        Repository<Hold> holds = factory.holds();
        Repository<LibrarySettings> settingsRepo = factory.settings();
        SettingsService settings = new SettingsService(settingsRepo);   // lending rules librarians can change
        DemoData.seedIfEmpty(members, rooms, catalog);

        SimulatedDate date = new SimulatedDate(startDate);
        IdGenerator ids = new IdGenerator(nextFreeId(members, loans, reservations, catalog, holds));

        // Observer: subject + subscribers
        LoanEvents events = new LoanEvents();
        NoticeLog notices = new NoticeLog();
        List<NotificationChannel> channels = java.util.stream.Stream.<NotificationChannel>of(
                new EmailChannel(new QuickMailClient(out)),   // Adapter over the vendor SDK
                new SmsChannel(out))
                .map(c -> (NotificationChannel) new LoggedChannel(c, notices, date::today))   // Decorator records every notice
                .toList();
        events.subscribe(new OverdueNoticeListener(members, channels));
        ActivityLog activity = new ActivityLog();
        events.subscribe(activity);

        // Strategy: one fine rule per reader type
        FinePolicy fines = new FinePolicy(settings::fineStrategy);   // numbers come from the current settings

        // Chain of Responsibility: order of eligibility checks
        EligibilityCheck eligibility = new ActiveMemberCheck();
        eligibility.then(new UnpaidFinesCheck(settings::fineLimit))
                   .then(new LoanLimitCheck(settings::maxLoans))
                   .then(new BookAvailableCheck())
                   .then(new HoldCheck(holds));

        MemberService memberService = new MemberService(members, ids);
        CatalogService catalogService = new CatalogService(catalog, ids);
        LoanService loanService = new LoanService(loans, memberService, catalogService,
                eligibility, fines, events, date, ids, settings::loanDays);

        // Waitlist: observes returns and cancellations to hand the book to the next reader
        HoldService holdService = new HoldService(holds, loanService, memberService, catalogService,
                channels, date, ids);
        events.subscribe(holdService);

        // Proxy wraps the real room service
        RoomBooking roomBooking = new AccessControlledRoomBooking(
                new RoomBookingService(rooms, reservations), rooms, members);

        // Logins, and full backups of every kind of data
        Repository<Account> accountRepo = factory.accounts();
        AccountService accountService = new AccountService(accountRepo, members::findById, date::today);
        CommandHistory history = new CommandHistory();
        BackupService backups = new BackupService(members, loans, rooms, reservations, catalog, holds,
                accountRepo, settingsRepo, ids, history, date);

        // Facade for the UI
        return new LibraryFacade(catalogService, loanService, memberService, roomBooking,
                history, activity, date, ids,
                List.of(new CsvBookImporter(), new TsvBookImporter()),    // Template Method variants
                holdService, notices, settings, accountService, backups);
    }

    /** Ids continue after the highest number already stored, so file data never clashes. */
    static long nextFreeId(Repository<Member> m, Repository<Loan> l,
                           Repository<RoomReservation> r, CatalogRepository c, Repository<Hold> h) {
        Stream<String> all = Stream.of(
                m.findAll().stream().map(Member::id),
                l.findAll().stream().map(Loan::id),
                r.findAll().stream().map(RoomReservation::id),
                c.loadRoot().books().map(b -> b.id()),
                h.findAll().stream().map(Hold::id)).flatMap(s -> s);
        long max = all.mapToLong(App::numberPart).max().orElse(0);
        return Math.max(1000, max + 1);
    }

    private static long numberPart(String id) {
        int dash = id.lastIndexOf('-');
        try {
            return Long.parseLong(id.substring(dash + 1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
