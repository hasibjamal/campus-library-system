package edu.campus.library.web;

import edu.campus.library.domain.account.Account;
import edu.campus.library.domain.account.Role;
import edu.campus.library.domain.catalog.Book;
import edu.campus.library.domain.catalog.CatalogComponent;
import edu.campus.library.domain.catalog.Section;
import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.hold.HoldStatus;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.member.MemberType;
import edu.campus.library.domain.room.Room;
import edu.campus.library.domain.room.RoomReservation;
import edu.campus.library.domain.settings.LibrarySettings;
import edu.campus.library.domain.settings.TypeRules;
import edu.campus.library.service.LibraryBackup;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * The backup file: plain JSON with one list per kind of data, so it can be read, checked and
 * kept outside the program. Dates are yyyy-MM-dd and money is text with two decimals.
 */
record BackupJson(String app, int format, String takenOn, List<MemberJ> members, List<LoanJ> loans, List<Room> rooms,
                  List<ReservationJ> reservations, NodeJ catalogue, List<HoldJ> holds, List<AccountJ> accounts,
                  SettingsJ settings) {

    static final String APP = "campus-library";

    record MemberJ(String id, String name, String email, String type, boolean active, String fineBalance) {
    }

    record LoanJ(String id, String bookId, String memberId, String createdOn, String borrowedOn, String dueDate,
                 String returnedOn, String fine, String state, int renewals) {
    }

    record ReservationJ(String id, String roomId, String memberId, String date, int startHour, int endHour,
                        String purpose) {
    }

    /** A section (with children) or a book. */
    record NodeJ(String section, List<NodeJ> children, BookJ book) {
    }

    record BookJ(String id, String title, String author, int year, String description, String coverUrl,
                 String isbn, int copies) {
    }

    record HoldJ(String id, String bookId, String memberId, String joinedOn, String status, String readyOn) {
    }

    record AccountJ(String username, String passwordHash, String role, String memberId, String createdOn) {
    }

    record RulesJ(int loanDays, int maxLoans, String finePerDay, int graceDays, String fineCap) {
    }

    record SettingsJ(RulesJ student, RulesJ staff, String fineLimit) {
    }

    // ------------------------------------------------------------------ to JSON

    static BackupJson of(LibraryBackup b) {
        return new BackupJson(APP, b.format(), b.takenOn().toString(),
                b.members().stream().map(m -> new MemberJ(m.id(), m.name(), m.email(), m.type().name(), m.isActive(),
                        m.fineBalance().toPlainString())).toList(),
                b.loans().stream().map(l -> new LoanJ(l.id(), l.bookId(), l.memberId(), str(l.createdOn()),
                        str(l.borrowedOn()), str(l.dueDate()), str(l.returnedOn()), l.fine().toPlainString(),
                        l.stateName(), l.renewals())).toList(),
                b.rooms(),
                b.reservations().stream().map(r -> new ReservationJ(r.id(), r.roomId(), r.memberId(), r.date().toString(),
                        r.startHour(), r.endHour(), r.purpose())).toList(),
                node(b.catalogue()),
                b.holds().stream().map(h -> new HoldJ(h.id(), h.bookId(), h.memberId(), str(h.joinedOn()),
                        h.status().name(), str(h.readyOn()))).toList(),
                b.accounts().stream().map(a -> new AccountJ(a.username(), a.passwordHash(), a.role().name(), a.memberId(),
                        a.createdOn().toString())).toList(),
                new SettingsJ(rules(b.settings().student()), rules(b.settings().staff()),
                        b.settings().fineLimit().toPlainString()));
    }

    private static NodeJ node(CatalogComponent c) {
        if (c instanceof Section s) {
            return new NodeJ(s.name(), s.children().stream().map(BackupJson::node).toList(), null);
        }
        Book x = (Book) c;
        return new NodeJ(null, null, new BookJ(x.id(), x.title(), x.author(), x.year(), x.description(), x.coverUrl(),
                x.isbn(), x.copies()));
    }

    private static RulesJ rules(TypeRules r) {
        return new RulesJ(r.loanDays(), r.maxLoans(), r.finePerDay().toPlainString(), r.graceDays(),
                r.fineCap().toPlainString());
    }

    // ------------------------------------------------------------------ from JSON

    /** Rebuilds the domain objects; any bad value becomes an IllegalArgumentException (400). */
    LibraryBackup toBackup() {
        if (!APP.equals(app)) {
            throw new IllegalArgumentException("This file is not a Campus Library backup");
        }
        try {
            return new LibraryBackup(format, LocalDate.parse(takenOn),
                    list(members).stream().map(m -> Member.restore(m.id(), m.name(), m.email(), MemberType.valueOf(m.type()),
                            m.active(), new BigDecimal(m.fineBalance()))).toList(),
                    list(loans).stream().map(l -> Loan.restore(l.id(), l.bookId(), l.memberId(), date(l.createdOn()),
                            date(l.borrowedOn()), date(l.dueDate()), date(l.returnedOn()), new BigDecimal(l.fine()),
                            l.state(), l.renewals())).toList(),
                    list(rooms),
                    list(reservations).stream().map(r -> RoomReservation.builder().id(r.id()).room(r.roomId())
                            .bookedBy(r.memberId()).on(LocalDate.parse(r.date())).from(r.startHour()).to(r.endHour())
                            .purpose(r.purpose()).build()).toList(),
                    section(Objects.requireNonNull(catalogue, "catalogue")),
                    list(holds).stream().map(h -> Hold.restore(h.id(), h.bookId(), h.memberId(), date(h.joinedOn()),
                            HoldStatus.valueOf(h.status()), date(h.readyOn()))).toList(),
                    list(accounts).stream().map(a -> new Account(a.username(), a.passwordHash(), Role.valueOf(a.role()),
                            a.memberId(), LocalDate.parse(a.createdOn()))).toList(),
                    new LibrarySettings(rules(Objects.requireNonNull(settings, "settings").student()),
                            rules(settings.staff()), new BigDecimal(settings.fineLimit())));
        } catch (NullPointerException | java.time.DateTimeException | IllegalStateException e) {
            throw new IllegalArgumentException("The backup is damaged: " + e.getMessage(), e);
        }
    }

    private static Section section(NodeJ n) {
        if (n.section() == null) {
            throw new IllegalArgumentException("The catalogue must start with a section");
        }
        Section s = new Section(n.section());
        for (NodeJ child : list(n.children())) {
            if (child.section() != null) {
                s.add(section(child));
            } else {
                BookJ x = Objects.requireNonNull(child.book(), "book");
                s.add(new Book(x.id(), x.title(), x.author(), x.year(), x.description(), x.coverUrl(), x.isbn(),
                        x.copies() < 1 ? 1 : x.copies()));
            }
        }
        return s;
    }

    private static TypeRules rules(RulesJ r) {
        Objects.requireNonNull(r, "rules");
        return new TypeRules(r.loanDays(), r.maxLoans(), new BigDecimal(r.finePerDay()), r.graceDays(),
                new BigDecimal(r.fineCap()));
    }

    private static <T> List<T> list(List<T> l) {
        return l == null ? List.of() : l;
    }

    private static LocalDate date(String s) {
        return s == null ? null : LocalDate.parse(s);
    }

    private static String str(LocalDate d) {
        return d == null ? null : d.toString();
    }
}
