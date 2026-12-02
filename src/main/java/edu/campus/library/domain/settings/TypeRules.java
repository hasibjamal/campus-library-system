package edu.campus.library.domain.settings;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Lending rules for one kind of reader.
 *
 * @param loanDays   days a book may be kept (and added by a renewal)
 * @param maxLoans   books one reader may hold at the same time
 * @param finePerDay fine for each late day after the grace days
 * @param graceDays  late days that are not charged
 * @param fineCap    the most one late book can cost
 */
public record TypeRules(int loanDays, int maxLoans, BigDecimal finePerDay, int graceDays, BigDecimal fineCap)
        implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public TypeRules {
        between("Loan days", loanDays, 1, 365);
        between("Max loans", maxLoans, 1, 50);
        between("Grace days", graceDays, 0, 60);
        finePerDay = money("Fine per day", finePerDay, "100.00");
        fineCap = money("Fine cap", fineCap, "1000.00");
    }

    static void between(String what, int value, int min, int max) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(what + " must be between " + min + " and " + max);
        }
    }

    static BigDecimal money(String what, BigDecimal value, String max) {
        if (value == null || value.signum() < 0 || value.compareTo(new BigDecimal(max)) > 0) {
            throw new IllegalArgumentException(what + " must be between 0.00 and " + max);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
