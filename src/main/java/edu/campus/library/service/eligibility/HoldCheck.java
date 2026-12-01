package edu.campus.library.service.eligibility;

import edu.campus.library.domain.Repository;
import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.hold.HoldStatus;

/** A returned book that is kept for the next reader on the waitlist may only go to that reader. */
public class HoldCheck extends EligibilityCheck {
    private final Repository<Hold> holds;

    public HoldCheck(Repository<Hold> holds) {
        this.holds = holds;
    }

    @Override
    protected void verify(LoanRequest r) {
        boolean keptForSomeoneElse = holds.findAll().stream()
                .anyMatch(h -> h.bookId().equals(r.book().id())
                        && h.status() == HoldStatus.READY
                        && !h.memberId().equals(r.member().id()));
        if (keptForSomeoneElse) {
            throw new LoanRefusedException("Book " + r.book().id() + " is kept for the next reader on the waitlist");
        }
    }
}
