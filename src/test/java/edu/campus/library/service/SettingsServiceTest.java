package edu.campus.library.service;

import edu.campus.library.domain.catalog.Book;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.member.MemberType;
import edu.campus.library.domain.settings.LibrarySettings;
import edu.campus.library.domain.settings.TypeRules;
import edu.campus.library.infra.persistence.InMemoryRepository;
import edu.campus.library.service.eligibility.LoanLimitCheck;
import edu.campus.library.service.eligibility.LoanRefusedException;
import edu.campus.library.service.eligibility.LoanRequest;
import edu.campus.library.service.eligibility.UnpaidFinesCheck;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static edu.campus.library.TestFixtures.student;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SettingsServiceTest {
    private final SettingsService settings = new SettingsService(new InMemoryRepository<>());

    private static LibrarySettings with(int studentDays, int studentMax, String perDay, String limit) {
        LibrarySettings d = LibrarySettings.defaults();
        return new LibrarySettings(new TypeRules(studentDays, studentMax, new BigDecimal(perDay), 0, new BigDecimal("20.00")),
                d.staff(), new BigDecimal(limit));
    }

    @Test
    void defaultsMatchTheOriginalRules() {
        assertEquals(MemberType.STUDENT.loanDays(), settings.loanDays(MemberType.STUDENT));
        assertEquals(MemberType.STAFF.maxLoans(), settings.maxLoans(MemberType.STAFF));
        assertEquals(new BigDecimal("5.00"), settings.fineLimit());
        assertEquals(new BigDecimal("1.50"), settings.fineStrategy(MemberType.STUDENT).fineFor(3));
        assertEquals(new BigDecimal("0.25"), settings.fineStrategy(MemberType.STAFF).fineFor(3), "staff have 2 grace days");
    }

    @Test
    void changesApplyToTheNextCheck() {
        Member m = student("M-1");
        Book b = new Book("B-1", "T", "A", 2000);
        LoanLimitCheck limit = new LoanLimitCheck(settings::maxLoans);
        assertThrows(LoanRefusedException.class, () -> limit.check(new LoanRequest(m, b, 3, true)));
        settings.update(with(21, 5, "1.00", "2.00"));
        assertDoesNotThrow(() -> limit.check(new LoanRequest(m, b, 3, true)));
        assertEquals(21, settings.loanDays(MemberType.STUDENT));
        assertEquals(new BigDecimal("3.00"), settings.fineStrategy(MemberType.STUDENT).fineFor(3));

        m.addFine(new BigDecimal("3.00"));
        UnpaidFinesCheck fines = new UnpaidFinesCheck(settings::fineLimit);
        assertThrows(LoanRefusedException.class, () -> fines.check(new LoanRequest(m, b, 0, true)), "limit is now 2.00");
        settings.reset();
        assertDoesNotThrow(() -> fines.check(new LoanRequest(m, b, 0, true)));
    }

    @Test
    void nonsenseIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> with(0, 3, "0.50", "5.00"));
        assertThrows(IllegalArgumentException.class, () -> with(14, 0, "0.50", "5.00"));
        assertThrows(IllegalArgumentException.class, () -> with(14, 3, "-1", "5.00"));
        assertThrows(IllegalArgumentException.class, () -> with(14, 3, "0.50", "5000"));
        assertEquals(new BigDecimal("0.50"), with(14, 3, "0.5", "5").student().finePerDay(), "money gets two decimals");
    }
}
