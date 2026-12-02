package edu.campus.library.web;

import edu.campus.library.domain.catalog.CatalogEntry;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.room.RoomReservation;

import java.time.LocalDate;

/** JSON shapes of the REST API. Views go out, inputs come in. Dates are ISO strings. */
public final class Dtos {
    private Dtos() {
    }

    public record BookView(String id, String title, String author, int year, String section, boolean available,
                           int waitlist, String description, String coverUrl, String isbn, int copies, int copiesFree) {
        static BookView of(CatalogEntry e, int copiesFree, int waitlist) {
            return new BookView(e.book().id(), e.book().title(), e.book().author(), e.book().year(),
                    e.sectionPath(), copiesFree > 0, waitlist, e.book().description(), e.book().coverUrl(),
                    e.book().isbn(), e.book().copies(), copiesFree);
        }
    }

    public record HoldInput(String memberId, String bookId) {
    }

    public record RulesInput(Integer loanDays, Integer maxLoans, java.math.BigDecimal finePerDay, Integer graceDays,
                             java.math.BigDecimal fineCap) {
    }

    public record SettingsInput(RulesInput student, RulesInput staff, java.math.BigDecimal fineLimit) {
    }

    public record NoticeView(long number, String date, String channel, String memberId, String memberName,
                             String subject, String body) {
        static NoticeView of(edu.campus.library.service.notice.Notice n) {
            return new NoticeView(n.number(), n.date().toString(), n.channel(), n.memberId(), n.memberName(),
                    n.subject(), n.body());
        }
    }

    public record HoldView(String id, String bookId, String bookTitle, String memberId, String memberName,
                           String joinedOn, String status, String readyOn, int position) {
    }

    /** description and coverUrl are optional; on PUT, leaving them out keeps the current values. */
    public record BookInput(String section, String title, String author, Integer year,
                            String description, String coverUrl, String isbn, Integer copies) {
    }

    public record MemberView(String id, String name, String email, String type, boolean active,
                             String fineBalance, int activeLoans) {
        static MemberView of(Member m, int activeLoans) {
            return new MemberView(m.id(), m.name(), m.email(), m.type().name(), m.isActive(),
                    m.fineBalance().toPlainString(), activeLoans);
        }
    }

    public record MemberInput(String name, String email, String type) {
    }

    public record LoginInput(String username, String password) {
    }

    public record SignUpInput(String username, String password, String memberId, String email) {
    }

    public record PasswordInput(String oldPassword, String newPassword) {
    }

    public record ActiveInput(Boolean active) {
    }

    public record PaymentInput(String amount) {
    }

    public record LoanView(String id, String bookId, String bookTitle, String memberId, String memberName,
                           String state, String createdOn, String borrowedOn, String dueDate, String returnedOn,
                           String fine, int renewals, long daysLate) {
        static LoanView of(Loan l, String bookTitle, String memberName, LocalDate today) {
            return new LoanView(l.id(), l.bookId(), bookTitle, l.memberId(), memberName, l.stateName(),
                    str(l.createdOn()), str(l.borrowedOn()), str(l.dueDate()), str(l.returnedOn()),
                    l.fine().toPlainString(), l.renewals(), l.holdsBook() ? l.daysLate(today) : 0);
        }
    }

    public record LoanInput(String memberId, String bookId, Boolean reserveOnly) {
    }

    public record ReservationView(String id, String roomId, String roomName, String memberId, String date,
                                  int startHour, int endHour, String purpose) {
        static ReservationView of(RoomReservation r, String roomName) {
            return new ReservationView(r.id(), r.roomId(), roomName, r.memberId(), r.date().toString(),
                    r.startHour(), r.endHour(), r.purpose());
        }
    }

    public record ReservationInput(String memberId, String roomId, String date, Integer from, Integer to,
                                   String purpose) {
    }

    public record AdvanceInput(Integer days) {
    }

    public record ErrorView(int status, String error) {
    }

    private static String str(LocalDate d) {
        return d == null ? null : d.toString();
    }
}
