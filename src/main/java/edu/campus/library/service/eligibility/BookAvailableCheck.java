package edu.campus.library.service.eligibility;

public class BookAvailableCheck extends EligibilityCheck {
    @Override
    protected void verify(LoanRequest r) {
        if (r.memberHasCopy()) {
            throw new LoanRefusedException("Member " + r.member().id() + " already has a copy of " + r.book().id());
        }
        if (!r.bookAvailable()) {
            throw new LoanRefusedException("Book " + r.book().id() + " is already on loan or reserved"
                    + (r.book().copies() > 1 ? " (all " + r.book().copies() + " copies)" : ""));
        }
    }
}
