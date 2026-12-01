package edu.campus.library.service.eligibility;

import edu.campus.library.domain.Repository;
import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.hold.HoldStatus;

/**
 * Copies kept for readers on the waitlist may only go to those readers: a loan is refused when every
 * free copy is kept for somebody else.
 */
public class HoldCheck extends EligibilityCheck {
    private final Repository<Hold> holds;

    public HoldCheck(Repository<Hold> holds) {
        this.holds = holds;
    }

    @Override
    protected void verify(LoanRequest r) {
        long keptForOthers = holds.findAll().stream()
                .filter(h -> h.bookId().equals(r.book().id())
                        && h.status() == HoldStatus.READY
                        && !h.memberId().equals(r.member().id()))
                .count();
        boolean ownHoldReady = holds.findAll().stream()
                .anyMatch(h -> h.bookId().equals(r.book().id()) && h.status() == HoldStatus.READY
                        && h.memberId().equals(r.member().id()));
        if (!ownHoldReady && keptForOthers > 0 && keptForOthers >= r.copiesFree()) {
            throw new LoanRefusedException("Book " + r.book().id() + " is kept for the next reader on the waitlist");
        }
    }
}
