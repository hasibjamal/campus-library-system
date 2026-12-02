package edu.campus.library.service.eligibility;

import java.math.BigDecimal;
import java.util.function.Supplier;

public class UnpaidFinesCheck extends EligibilityCheck {
    private final Supplier<BigDecimal> limit;

    public UnpaidFinesCheck(BigDecimal limit) {
        this(() -> limit);
    }

    /** The limit is read on every check, so a settings change applies at once. */
    public UnpaidFinesCheck(Supplier<BigDecimal> limit) {
        this.limit = limit;
    }

    @Override
    protected void verify(LoanRequest r) {
        BigDecimal max = limit.get();
        if (r.member().fineBalance().compareTo(max) > 0) {
            throw new LoanRefusedException("Unpaid fines " + r.member().fineBalance()
                    + " exceed the limit of " + max);
        }
    }
}
