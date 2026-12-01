package edu.campus.library.service;

import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.hold.HoldStatus;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.member.MemberType;
import edu.campus.library.infra.persistence.InMemoryRepositoryFactory;
import edu.campus.library.service.eligibility.LoanRefusedException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CopiesAndIsbnTest {
    private final LibraryWorld w = new LibraryWorld(new InMemoryRepositoryFactory());
    private final Member third = w.members.register("Third Reader", "third@campus.edu", MemberType.STUDENT);

    @Test
    void isbnIsCleanedAndChecked() {
        assertEquals("9780201633610", CatalogService.cleanIsbn("978-0-201-63361-0"));
        assertEquals("0306406152", CatalogService.cleanIsbn("0 306 40615 2"));
        assertEquals("080442957X", CatalogService.cleanIsbn("0-8044-2957-x"));
        assertEquals("", CatalogService.cleanIsbn("  "));
        assertThrows(IllegalArgumentException.class, () -> CatalogService.cleanIsbn("978-0-201-63361-1"), "wrong check digit");
        assertThrows(IllegalArgumentException.class, () -> CatalogService.cleanIsbn("12345"));
    }

    @Test
    void isbnIsUniqueAndCanBeFound() {
        w.catalog.setStock("B-1", "978-0-201-63361-0", 2);
        assertEquals("B-1", w.catalog.findByIsbn("9780201633610").orElseThrow().id());
        assertThrows(IllegalStateException.class, () -> w.catalog.setStock("B-2", "9780201633610", 1));
        assertThrows(IllegalArgumentException.class, () -> w.catalog.setStock("B-2", "", 0));
        assertThrows(IllegalArgumentException.class, () -> w.catalog.setStock("B-2", "", 100));
        assertEquals(2, w.catalog.updateBook("B-1", "Renamed", "A", 2001).copies(), "editing keeps the copies");
    }

    @Test
    void severalCopiesCanBeOutAtOnce() {
        w.catalog.setStock("B-1", "", 2);
        w.loans.borrow("M-1", "B-1");
        assertTrue(w.loans.isAvailable("B-1"));
        assertEquals(1, w.loans.copiesFree("B-1"));
        LoanRefusedException twice = assertThrows(LoanRefusedException.class, () -> w.loans.borrow("M-1", "B-1"));
        assertTrue(twice.getMessage().contains("already has a copy"));
        w.loans.borrow("M-2", "B-1");
        assertFalse(w.loans.isAvailable("B-1"));
        LoanRefusedException none = assertThrows(LoanRefusedException.class, () -> w.loans.borrow(third.id(), "B-1"));
        assertTrue(none.getMessage().contains("all 2 copies"), none.getMessage());
    }

    @Test
    void waitlistKeepsOneCopyPerWaitingReader() {
        w.catalog.setStock("B-1", "", 2);
        Loan a = w.loans.borrow("M-1", "B-1");
        Loan b = w.loans.borrow("M-2", "B-1");
        Hold h = w.holds.join(third.id(), "B-1");
        w.loans.returnBook(a.id());
        assertEquals(HoldStatus.READY, w.holds.get(h.id()).status());
        assertThrows(LoanRefusedException.class, () -> w.loans.borrow("M-1", "B-1"), "the free copy is kept for the waitlist");
        w.loans.returnBook(b.id());
        assertEquals(1, w.holds.openHoldsFor("B-1").size(), "a second free copy is not kept when nobody else waits");
        w.loans.borrow("M-1", "B-1");
        w.loans.borrow(third.id(), "B-1");
        assertEquals(HoldStatus.FULFILLED, w.holds.get(h.id()).status());
    }
}
