package edu.campus.library.service;

import edu.campus.library.domain.Repository;
import edu.campus.library.domain.fine.DailyCappedFine;
import edu.campus.library.domain.fine.FineStrategy;
import edu.campus.library.domain.member.MemberType;
import edu.campus.library.domain.settings.LibrarySettings;
import edu.campus.library.domain.settings.TypeRules;

import java.math.BigDecimal;

/**
 * The current lending rules. Loan length, loan limit, fines and the unpaid-fine limit are read
 * from here every time they are needed, so a change applies to the next loan, return or check.
 */
public class SettingsService {
    private final Repository<LibrarySettings> store;

    public SettingsService(Repository<LibrarySettings> store) {
        this.store = store;
    }

    public LibrarySettings current() {
        return store.findById(LibrarySettings.ID).orElseGet(LibrarySettings::defaults);
    }

    public LibrarySettings update(LibrarySettings settings) {
        return store.save(settings);
    }

    public LibrarySettings reset() {
        return store.save(LibrarySettings.defaults());
    }

    public int loanDays(MemberType type) {
        return current().rulesFor(type).loanDays();
    }

    public int maxLoans(MemberType type) {
        return current().rulesFor(type).maxLoans();
    }

    public BigDecimal fineLimit() {
        return current().fineLimit();
    }

    /** The Strategy for this reader type, built from the current numbers. */
    public FineStrategy fineStrategy(MemberType type) {
        TypeRules r = current().rulesFor(type);
        return new DailyCappedFine(r.finePerDay(), r.graceDays(), r.fineCap());
    }
}
