package edu.campus.library;

import edu.campus.library.domain.member.MemberType;
import edu.campus.library.infra.persistence.InMemoryRepositoryFactory;
import edu.campus.library.infra.persistence.FileRepositoryFactory;
import edu.campus.library.service.LibraryBackup;
import edu.campus.library.service.LibraryFacade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import static edu.campus.library.TestFixtures.DAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A backup taken from one library and restored into another gives the same data. */
class AppBackupTest {
    @TempDir
    Path dir;

    private static LibraryFacade library(edu.campus.library.infra.persistence.RepositoryFactory f) {
        return App.build(f, DAY, new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
    }

    @Test
    void restoreReplacesEverythingAndKeepsIdsUnique() {
        LibraryFacade source = library(new InMemoryRepositoryFactory());
        source.registerMember("Nur Alieva", "nur@campus.edu", MemberType.STUDENT);
        source.borrow("M-1", "B-1");
        source.accounts().ensureLibrarian("librarian", "library123");
        LibraryBackup backup = source.backup();

        LibraryFacade target = library(new FileRepositoryFactory(dir));
        target.addBook("Art", "Ways of Seeing", "John Berger", 1972);
        target.restore(backup);

        assertEquals(source.members().size(), target.members().size());
        assertEquals(1, target.loans().size());
        assertTrue(target.catalogueEntries().stream().noneMatch(e -> e.book().title().equals("Ways of Seeing")),
                "data that was not in the backup is gone");
        assertTrue(target.accounts().check("librarian", "library123").isPresent(), "accounts come back with their hashes");
        String fresh = target.registerMember("New Reader", "new@campus.edu", MemberType.STUDENT).id();
        assertTrue(source.members().stream().noneMatch(m -> m.id().equals(fresh)), "new ids do not clash with restored ones");
        assertTrue(target.activity().stream().anyMatch(l -> l.contains("RESTORED")));
    }

    @Test
    void brokenBackupChangesNothing() {
        LibraryFacade lib = library(new InMemoryRepositoryFactory());
        LibraryBackup good = lib.backup();
        LibraryBackup orphanLoan = new LibraryBackup(good.format(), good.takenOn(), List.of(),
                List.of(edu.campus.library.domain.loan.Loan.restore("L-1", "B-1", "M-9", DAY, DAY, DAY.plusDays(14), null,
                        java.math.BigDecimal.ZERO, "BORROWED", 0)),
                good.rooms(), good.reservations(), good.catalogue(), good.holds(), good.accounts(), good.settings());
        int before = lib.members().size();
        assertThrows(IllegalArgumentException.class, () -> lib.restore(orphanLoan));
        assertEquals(before, lib.members().size());
        LibraryBackup wrongFormat = new LibraryBackup(99, good.takenOn(), good.members(), good.loans(), good.rooms(),
                good.reservations(), good.catalogue(), good.holds(), good.accounts(), good.settings());
        assertThrows(IllegalArgumentException.class, () -> lib.restore(wrongFormat));
    }
}
