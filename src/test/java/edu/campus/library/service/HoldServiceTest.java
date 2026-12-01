package edu.campus.library.service;

import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.hold.HoldStatus;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.member.MemberType;
import edu.campus.library.infra.persistence.InMemoryRepositoryFactory;
import edu.campus.library.service.eligibility.LoanRefusedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Waitlist: queue order, promotion on return (Observer) and the HoldCheck chain link. */
class HoldServiceTest {
    private LibraryWorld w;
    private Member third;

    @BeforeEach
    void setUp() {
        w = new LibraryWorld(new InMemoryRepositoryFactory());
        third = w.members.register("Third Reader", "third@campus.edu", MemberType.STUDENT);
    }

    @Test
    void onlyBooksThatAreNotFreeHaveAWaitlist() {
        assertThrows(IllegalStateException.class, () -> w.holds.join("M-1", "B-1"), "free book: lend it directly");
        w.loans.borrow("M-1", "B-1");
        assertThrows(IllegalStateException.class, () -> w.holds.join("M-1", "B-1"), "already has it");
        w.holds.join("M-2", "B-1");
        assertThrows(IllegalStateException.class, () -> w.holds.join("M-2", "B-1"), "already waiting");
        assertThrows(NoSuchElementException.class, () -> w.holds.join("M-404", "B-1"));
    }

    @Test
    void returnKeepsTheBookForTheFirstReaderAndNotifiesThem() {
        Loan loan = w.loans.borrow("M-1", "B-1");
        Hold first = w.holds.join("M-2", "B-1");
        w.date.advanceDays(1);
        Hold second = w.holds.join(third.id(), "B-1");
        assertEquals(1, w.holds.position(first));
        assertEquals(2, w.holds.position(second));

        w.loans.returnBook(loan.id());
        assertEquals(HoldStatus.READY, w.holds.get(first.id()).status());
        assertEquals(0, w.holds.position(w.holds.get(first.id())));
        assertEquals(1, w.holds.position(w.holds.get(second.id())));
        assertTrue(w.channel.sent.stream().anyMatch(s -> s.startsWith("M-2|Your book is ready")));

        LoanRefusedException refused = assertThrows(LoanRefusedException.class, () -> w.loans.borrow(third.id(), "B-1"));
        assertTrue(refused.getMessage().contains("kept for the next reader"));

        w.loans.borrow("M-2", "B-1");
        assertEquals(HoldStatus.FULFILLED, w.holds.get(first.id()).status());
        assertEquals(HoldStatus.WAITING, w.holds.get(second.id()).status(), "still waiting for the next return");
    }

    @Test
    void cancellingAReadyHoldPassesTheBookOn() {
        Loan reservation = w.loans.reserve("M-1", "B-2");
        Hold first = w.holds.join("M-2", "B-2");
        Hold second = w.holds.join(third.id(), "B-2");
        w.loans.cancelReservation(reservation.id());
        assertEquals(HoldStatus.READY, w.holds.get(first.id()).status(), "a cancelled reservation frees the book too");

        w.holds.cancel(first.id());
        assertEquals(HoldStatus.CANCELLED, w.holds.get(first.id()).status());
        assertEquals(HoldStatus.READY, w.holds.get(second.id()).status());
        assertEquals(2, w.holds.all().size());
        assertEquals(1, w.holds.holdsOf("M-2").size());
        assertThrows(IllegalStateException.class, () -> w.holds.cancel(first.id()));
    }
}
