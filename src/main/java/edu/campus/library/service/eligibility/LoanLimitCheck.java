package edu.campus.library.service.eligibility;

import edu.campus.library.domain.member.MemberType;

import java.util.function.ToIntFunction;

public class LoanLimitCheck extends EligibilityCheck {
    private final ToIntFunction<MemberType> maxLoans;

    public LoanLimitCheck() {
        this(MemberType::maxLoans);
    }

    /** The limit per reader type is read on every check, e.g. from the library settings. */
    public LoanLimitCheck(ToIntFunction<MemberType> maxLoans) {
        this.maxLoans = maxLoans;
    }

    @Override
    protected void verify(LoanRequest r) {
        int max = maxLoans.applyAsInt(r.member().type());
        if (r.activeLoans() >= max) {
            throw new LoanRefusedException("Loan limit of " + max + " reached");
        }
    }
}
