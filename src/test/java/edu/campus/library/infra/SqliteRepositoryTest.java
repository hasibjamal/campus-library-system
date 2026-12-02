package edu.campus.library.infra;

import edu.campus.library.domain.Repository;
import edu.campus.library.domain.catalog.Book;
import edu.campus.library.domain.catalog.CatalogRepository;
import edu.campus.library.domain.catalog.Section;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.room.Room;
import edu.campus.library.domain.room.RoomReservation;
import edu.campus.library.domain.fine.DailyCappedFine;
import edu.campus.library.infra.persistence.RepositoryFactory;
import edu.campus.library.infra.persistence.sqlite.SqliteRepositoryFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import static edu.campus.library.TestFixtures.DAY;
import static edu.campus.library.TestFixtures.student;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The same repository contract, now on a real SQLite database file. */
class SqliteRepositoryTest extends RepositoryContractTest {
    @TempDir
    Path dir;

    @Override
    protected RepositoryFactory factory() {
        return new SqliteRepositoryFactory(dir.resolve("test.db"));
    }

    private RepositoryFactory reopen() {
        return new SqliteRepositoryFactory(dir.resolve("test.db"));
    }

    @Test
    void memberWithFinesSurvivesReopening() {
        Member m = student("M-1");
        m.addFine(new BigDecimal("3.50"));
        m.deactivate();
        repo.save(m);
        Member back = reopen().members().findById("M-1").orElseThrow();
        assertEquals(new BigDecimal("3.50"), back.fineBalance());
        assertFalse(back.isActive());
        assertEquals("M-1@campus.edu", back.email());
    }

    @Test
    void updateKeepsListOrder() {
        repo.save(student("M-1"));
        repo.save(student("M-2"));
        Member first = student("M-1");
        first.rename("Renamed", "r@campus.edu");
        repo.save(first);
        List<Member> all = reopen().members().findAll();
        assertEquals(List.of("M-1", "M-2"), all.stream().map(Member::id).toList());
        assertEquals("Renamed", all.get(0).name());
    }

    @Test
    void loanStateDatesAndRenewalsArePersisted() {
        Repository<Loan> loans = factory().loans();
        Loan l = new Loan("L-1", "B-1", "M-1", DAY);
        l.pickUp(DAY, 14);
        l.renew(DAY.plusDays(5), 14);
        loans.save(l);
        Loan back = reopen().loans().findById("L-1").orElseThrow();
        assertEquals("BORROWED", back.stateName());
        assertEquals(DAY.plusDays(28), back.dueDate());
        assertEquals(1, back.renewals());
        back.returnItem(DAY.plusDays(30), DailyCappedFine.student());
        loans.save(back);
        Loan returned = reopen().loans().findById("L-1").orElseThrow();
        assertEquals("RETURNED", returned.stateName());
        assertEquals(new BigDecimal("1.00"), returned.fine());
        assertEquals(DAY.plusDays(30), returned.returnedOn());
    }

    @Test
    void roomsAndReservationsArePersisted() {
        factory().rooms().save(new Room("RM-1", "Study Room A", 4, false));
        factory().roomReservations().save(RoomReservation.builder().id("R-1").room("RM-1").bookedBy("M-1")
                .on(DAY).from(10).to(12).purpose("group work").build());
        RepositoryFactory f = reopen();
        assertTrue(f.rooms().findById("RM-1").orElseThrow().capacity() == 4);
        RoomReservation r = f.roomReservations().findById("R-1").orElseThrow();
        assertEquals("group work", r.purpose());
        assertEquals(12, r.endHour());
        f.roomReservations().deleteById("R-1");
        assertTrue(reopen().roomReservations().findAll().isEmpty());
    }

    @Test
    void catalogueTreeKeepsStructureAndOrder() {
        CatalogRepository c = factory().catalog();
        Section root = new Section("Catalogue");
        Section science = new Section("Science");
        science.add(new Section("Computing").add(new Book("B-1", "Design Patterns", "Gamma", 1994))
                .add(new Book("B-2", "Refactoring", "Fowler", 1999)));
        root.add(science).add(new Book("B-3", "Sapiens", "Harari", 2011));
        c.saveRoot(root);

        Section back = reopen().catalog().loadRoot();
        assertEquals("Catalogue", back.name());
        assertEquals(3, back.books().count());
        Section computing = back.subSection("Science").orElseThrow().subSection("Computing").orElseThrow();
        assertEquals(List.of("B-1", "B-2"), computing.books().map(Book::id).toList());
        assertEquals("Sapiens", back.children().get(1).name());

        back.removeBook("B-2");
        CatalogRepository again = reopen().catalog();
        again.saveRoot(back);
        assertEquals(2, reopen().catalog().loadRoot().books().count());
    }

    @Test
    void holdsArePersisted() {
        edu.campus.library.domain.hold.Hold h = new edu.campus.library.domain.hold.Hold("H-1", "B-1", "M-1", DAY);
        h.markReady(DAY.plusDays(2));
        factory().holds().save(h);
        edu.campus.library.domain.hold.Hold back = reopen().holds().findById("H-1").orElseThrow();
        assertEquals(edu.campus.library.domain.hold.HoldStatus.READY, back.status());
        assertEquals(DAY.plusDays(2), back.readyOn());
        assertEquals("M-1", back.memberId());
    }

    @Test
    void bookDetailsArePersisted() {
        Section root = new Section("Catalogue");
        root.add(new Book("B-1", "Sapiens", "Harari", 2011, "A brief history of humankind.", "https://example.org/sapiens.jpg"));
        factory().catalog().saveRoot(root);
        Book back = reopen().catalog().loadRoot().books().findFirst().orElseThrow();
        assertEquals("A brief history of humankind.", back.description());
        assertEquals("https://example.org/sapiens.jpg", back.coverUrl());
    }

    @Test
    void olderDatabaseFilesGainTheNewBookColumns() throws Exception {
        Path old = dir.resolve("old.db");
        try (java.sql.Connection c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + old);
             java.sql.Statement st = c.createStatement()) {
            st.execute("CREATE TABLE books (id TEXT PRIMARY KEY, section_id INTEGER NOT NULL, title TEXT NOT NULL,"
                    + " author TEXT NOT NULL, year INTEGER NOT NULL, position INTEGER NOT NULL)");
            st.execute("CREATE TABLE sections (id INTEGER PRIMARY KEY, parent_id INTEGER, name TEXT NOT NULL, position INTEGER NOT NULL)");
            st.execute("INSERT INTO sections VALUES (1, NULL, 'Catalogue', 0)");
            st.execute("INSERT INTO books VALUES ('B-1', 1, 'Sapiens', 'Harari', 2011, 0)");
        }
        Book back = new SqliteRepositoryFactory(old).catalog().loadRoot().books().findFirst().orElseThrow();
        assertEquals("Sapiens", back.title());
        assertEquals("", back.description());
        assertEquals("", back.isbn());
        assertEquals(1, back.copies(), "older files mean one copy");
    }

    @Test
    void accountsArePersisted() {
        factory().accounts().save(new edu.campus.library.domain.account.Account("aigerim", "pbkdf2$hash",
                edu.campus.library.domain.account.Role.MEMBER, "M-1", DAY));
        factory().accounts().save(new edu.campus.library.domain.account.Account("dana", "pbkdf2$other",
                edu.campus.library.domain.account.Role.LIBRARIAN, null, DAY));
        var back = reopen().accounts().findById("aigerim").orElseThrow();
        assertEquals("M-1", back.memberId());
        assertEquals(edu.campus.library.domain.account.Role.MEMBER, back.role());
        assertEquals(null, reopen().accounts().findById("dana").orElseThrow().memberId());
    }

    @Test
    void isbnAndCopiesArePersisted() {
        Section root = new Section("Catalogue");
        root.add(new Book("B-1", "Design Patterns", "Gamma", 1994, "", "", "9780201633610", 3));
        factory().catalog().saveRoot(root);
        Book back = reopen().catalog().loadRoot().books().findFirst().orElseThrow();
        assertEquals("9780201633610", back.isbn());
        assertEquals(3, back.copies());
    }

    @Test
    void settingsArePersisted() {
        var d = edu.campus.library.domain.settings.LibrarySettings.defaults();
        var changed = new edu.campus.library.domain.settings.LibrarySettings(
                new edu.campus.library.domain.settings.TypeRules(21, 4, new java.math.BigDecimal("0.75"), 1, new java.math.BigDecimal("15.00")),
                d.staff(), new java.math.BigDecimal("3.50"));
        factory().settings().save(changed);
        var back = reopen().settings().findById("library").orElseThrow();
        assertEquals(21, back.student().loanDays());
        assertEquals(new java.math.BigDecimal("0.75"), back.student().finePerDay());
        assertEquals(new java.math.BigDecimal("3.50"), back.fineLimit());
        assertEquals(10, back.staff().maxLoans());
    }

    @Test
    void seedScriptGivesTheSameDataAsTheDemoData() throws Exception {
        Path seeded = dir.resolve("seeded.db");
        Path root = java.nio.file.Files.exists(Path.of("database")) ? Path.of("database") : Path.of("..", "database");
        try (java.sql.Connection c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + seeded);
             java.sql.Statement st = c.createStatement()) {
            for (String file : new String[] {"schema.sql", "seed.sql"}) {
                String sql = java.nio.file.Files.readString(root.resolve(file));
                for (String statement : edu.campus.library.infra.persistence.sqlite.SchemaScript.statements(sql)) {
                    st.execute(statement);
                }
            }
        }
        SqliteRepositoryFactory f = new SqliteRepositoryFactory(seeded);
        assertEquals(3, f.members().findAll().size());
        assertEquals(3, f.rooms().findAll().size());
        assertEquals(6, f.catalog().loadRoot().books().count());
        assertEquals("Design Patterns", f.catalog().loadRoot().findBook("B-1").orElseThrow().title());
        assertEquals(14, f.settings().findById("library").orElseThrow().student().loanDays());
    }
}
