package edu.campus.library.service;

import edu.campus.library.domain.catalog.AuthorIndexReport;
import edu.campus.library.domain.catalog.Book;
import edu.campus.library.domain.catalog.BookListingReport;
import edu.campus.library.domain.catalog.CatalogEntry;
import edu.campus.library.domain.catalog.CatalogueTreeReport;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.member.MemberType;
import edu.campus.library.domain.room.Room;
import edu.campus.library.domain.room.RoomReservation;
import edu.campus.library.service.command.CancelRoomCommand;
import edu.campus.library.service.command.CommandHistory;
import edu.campus.library.service.command.ReserveRoomCommand;
import edu.campus.library.service.importing.CatalogImporter;
import edu.campus.library.service.importing.ImportReport;

import java.io.Reader;

import java.math.BigDecimal;
import java.util.NoSuchElementException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Facade (L10): one simple API for the UI over the catalogue, loan, member
 * and room subsystems. The UI depends on this class only.
 */
public class LibraryFacade {
    private final CatalogService catalog;
    private final LoanService loans;
    private final MemberService members;
    private final RoomBooking rooms;
    private final CommandHistory history;
    private final ActivityLog activity;
    private final SimulatedDate date;
    private final IdGenerator ids;
    private final Map<String, CatalogImporter> importers;
    private final HoldService holds;
    private final edu.campus.library.service.notice.NoticeLog notices;
    private final SettingsService settings;
    private final edu.campus.library.service.auth.AccountService accounts;
    private final BackupService backups;

    public LibraryFacade(CatalogService catalog, LoanService loans, MemberService members,
                         RoomBooking rooms, CommandHistory history, ActivityLog activity,
                         SimulatedDate date, IdGenerator ids, List<CatalogImporter> importers,
                         HoldService holds, edu.campus.library.service.notice.NoticeLog notices,
                         SettingsService settings, edu.campus.library.service.auth.AccountService accounts,
                         BackupService backups) {
        this.catalog = catalog;
        this.loans = loans;
        this.members = members;
        this.rooms = rooms;
        this.history = history;
        this.activity = activity;
        this.date = date;
        this.ids = ids;
        this.holds = holds;
        this.notices = notices;
        this.settings = settings;
        this.accounts = accounts;
        this.backups = backups;
        this.importers = importers.stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(CatalogImporter::format, i -> i));
    }

    // ----- accounts and backups -----
    public edu.campus.library.service.auth.AccountService accounts() {
        return accounts;
    }

    public LibraryBackup backup() {
        return backups.take();
    }

    /** Replaces all data with the backup; the undo history is cleared because it refers to the old data. */
    public void restore(LibraryBackup backup) {
        backups.restore(backup);
        activity.record(date.today() + " RESTORED backup taken on " + backup.takenOn());
    }

    // ----- settings -----
    public edu.campus.library.domain.settings.LibrarySettings settings() {
        return settings.current();
    }

    public edu.campus.library.domain.settings.LibrarySettings updateSettings(
            edu.campus.library.domain.settings.LibrarySettings changed) {
        edu.campus.library.domain.settings.LibrarySettings saved = settings.update(changed);
        activity.record(date.today() + " SETTINGS lending rules changed");
        return saved;
    }

    public edu.campus.library.domain.settings.LibrarySettings resetSettings() {
        edu.campus.library.domain.settings.LibrarySettings saved = settings.reset();
        activity.record(date.today() + " SETTINGS lending rules reset to the defaults");
        return saved;
    }

    // ----- notices -----
    /** Every message sent to members, newest first. */
    public List<edu.campus.library.service.notice.Notice> notices() {
        return notices.all();
    }

    public List<edu.campus.library.service.notice.Notice> noticesFor(String memberId) {
        return notices.forMember(memberId);
    }

    // ----- waitlist -----
    public edu.campus.library.domain.hold.Hold joinWaitlist(String memberId, String bookId) {
        edu.campus.library.domain.hold.Hold h = holds.join(memberId, bookId);
        activity.record(date.today() + " WAITLIST hold=" + h.id() + " member=" + memberId + " book=" + bookId);
        return h;
    }

    public edu.campus.library.domain.hold.Hold leaveWaitlist(String holdId) {
        edu.campus.library.domain.hold.Hold h = holds.cancel(holdId);
        activity.record(date.today() + " UNWAITLIST hold=" + h.id() + " member=" + h.memberId() + " book=" + h.bookId());
        return h;
    }

    public List<edu.campus.library.domain.hold.Hold> waitlistFor(String bookId) {
        return holds.openHoldsFor(bookId);
    }

    public List<edu.campus.library.domain.hold.Hold> waitlistOf(String memberId) {
        return holds.holdsOf(memberId);
    }

    public List<edu.campus.library.domain.hold.Hold> allHolds() {
        return holds.all();
    }

    public int waitlistPosition(edu.campus.library.domain.hold.Hold hold) {
        return holds.position(hold);
    }

    // ----- catalogue -----
    public String catalogueTree() {
        return catalog.report(new CatalogueTreeReport());
    }

    public Map<String, TreeSet<String>> authorIndex() {
        return catalog.report(new AuthorIndexReport());
    }

    public List<Book> search(String text) {
        return catalog.search(text);
    }

    public Book addBook(String sectionPath, String title, String author, int year) {
        return catalog.addBook(sectionPath, title, author, year);
    }

    /** Imports books with the importer registered for the format (csv, tsv, ...). */
    public ImportReport importBooks(String format, Reader source) {
        CatalogImporter importer = importers.get(format.toLowerCase(java.util.Locale.ROOT));
        if (importer == null) {
            throw new NoSuchElementException("Unknown import format " + format + "; known: " + importers.keySet());
        }
        return importer.importFrom(source, catalog);
    }

    /** Every book with its section path (Visitor). */
    public List<CatalogEntry> catalogueEntries() {
        return catalog.report(new BookListingReport());
    }

    public Book book(String bookId) {
        return catalog.getBook(bookId);
    }

    public Book addBook(String sectionPath, String title, String author, int year, String description, String coverUrl) {
        return catalog.addBook(sectionPath, title, author, year, description, coverUrl);
    }

    /** Adds a book with all its fields; ISBN and copies are checked before anything is saved. */
    public Book addBook(String sectionPath, String title, String author, int year, String description, String coverUrl,
                        String isbn, int copies) {
        String clean = CatalogService.cleanIsbn(isbn);
        CatalogService.checkCopies(copies);
        catalog.findByIsbn(clean).ifPresent(b -> {
            throw new IllegalStateException("ISBN " + clean + " already belongs to " + b.id() + " \"" + b.title()
                    + "\"; add copies to that book instead");
        });
        Book added = catalog.addBook(sectionPath, title, author, year, description, coverUrl);
        return clean.isEmpty() && copies == 1 ? added : catalog.setStock(added.id(), clean, copies);
    }

    /** Sets ISBN and copies; there can never be fewer copies than are out right now. */
    public Book setBookStock(String bookId, String isbn, int copies) {
        int out = loans.copiesOut(bookId);
        if (copies < out) {
            throw new IllegalStateException(out + " copies of " + bookId + " are out; there must be at least that many");
        }
        return catalog.setStock(bookId, isbn, copies);
    }

    public int copiesFree(String bookId) {
        return loans.copiesFree(bookId);
    }

    public java.util.Optional<Book> findByIsbn(String isbn) {
        return catalog.findByIsbn(isbn);
    }

    public Book setBookDetails(String bookId, String description, String coverUrl) {
        return catalog.setDetails(bookId, description, coverUrl);
    }

    public Book updateBook(String bookId, String title, String author, int year) {
        return catalog.updateBook(bookId, title, author, year);
    }

    /** Deletes a book that is not reserved or on loan. */
    public void deleteBook(String bookId) {
        catalog.getBook(bookId);
        if (!loans.isAvailable(bookId)) {
            throw new IllegalStateException("Book " + bookId + " is on loan or reserved and cannot be deleted");
        }
        catalog.deleteBook(bookId);
    }

    public boolean isAvailable(String bookId) {
        return loans.isAvailable(bookId);
    }

    // ----- members -----
    public List<Member> members() {
        return members.all();
    }

    public Member member(String id) {
        return members.get(id);
    }

    public Member registerMember(String name, String email, MemberType type) {
        return members.register(name, email, type);
    }

    /** Inactive members cannot borrow or book rooms (eligibility chain and proxy). */
    public Member setMemberActive(String id, boolean active) {
        return members.setActive(id, active);
    }

    public Member updateMember(String id, String name, String email) {
        return members.update(id, name, email);
    }

    /** Deletes a member with no active loans and no unpaid fines. */
    public void deleteMember(String id) {
        Member m = members.get(id);
        if (!loans.activeLoansOf(id).isEmpty()) {
            throw new IllegalStateException("Member " + id + " still has active loans");
        }
        if (m.fineBalance().signum() > 0) {
            throw new IllegalStateException("Member " + id + " still has unpaid fines of " + m.fineBalance());
        }
        members.delete(id);
    }

    public BigDecimal payFine(String memberId, BigDecimal amount) {
        return members.payFine(memberId, amount);
    }

    // ----- loans -----
    public Loan borrow(String memberId, String bookId) {
        return loans.borrow(memberId, bookId);
    }

    public Loan reserveBook(String memberId, String bookId) {
        return loans.reserve(memberId, bookId);
    }

    public Loan pickUp(String loanId) {
        return loans.pickUp(loanId);
    }

    public Loan renew(String loanId) {
        return loans.renew(loanId);
    }

    public Loan returnBook(String loanId) {
        return loans.returnBook(loanId);
    }

    public Loan cancelReservation(String loanId) {
        return loans.cancelReservation(loanId);
    }

    public Loan loan(String loanId) {
        return loans.get(loanId);
    }

    public List<Loan> scanOverdue() {
        return loans.scanOverdue();
    }

    public List<Loan> loans() {
        return loans.all();
    }

    public List<String> activity() {
        return activity.lines();
    }

    // ----- rooms (every change goes through a Command so it can be undone) -----
    public List<Room> rooms() {
        return rooms.rooms();
    }

    public RoomReservation reserveRoom(String memberId, String roomId, LocalDate day,
                                       int from, int to, String purpose) {
        RoomReservation r = RoomReservation.builder()
                .id(ids.next("R"))
                .room(roomId)
                .bookedBy(memberId)
                .on(day)
                .from(from)
                .to(to)
                .purpose(purpose)
                .build();
        history.run(new ReserveRoomCommand(rooms, r));
        return r;
    }

    public void cancelRoom(String reservationId) {
        history.run(new CancelRoomCommand(rooms, reservationId));
    }

    public List<String> undoHistory() {
        return history.descriptions();
    }

    public Optional<String> undo() {
        return history.undo();
    }

    public List<RoomReservation> reservationsOn(LocalDate day) {
        return rooms.reservationsOn(day);
    }

    public static final int MAX_RANGE_DAYS = 31;

    /** Bookings from {@code from} to {@code to}, both included, ordered by day and start hour. */
    public List<RoomReservation> reservationsBetween(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("to must not be before from");
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(from, to) >= MAX_RANGE_DAYS) {
            throw new IllegalArgumentException("Ask for at most " + MAX_RANGE_DAYS + " days at a time");
        }
        List<RoomReservation> all = new java.util.ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            rooms.reservationsOn(d).stream()
                    .sorted(java.util.Comparator.comparingInt(RoomReservation::startHour))
                    .forEach(all::add);
        }
        return all;
    }

    // ----- reports -----
    /** Monthly figures for the last {@code months} calendar months, this month included. */
    public LibraryReport report(int months) {
        if (months < 1 || months > ReportBuilder.MAX_MONTHS) {
            throw new IllegalArgumentException("months must be between 1 and " + ReportBuilder.MAX_MONTHS);
        }
        LocalDate today = date.today();
        LocalDate from = java.time.YearMonth.from(today).minusMonths(months - 1L).atDay(1);
        List<RoomReservation> bookings = new java.util.ArrayList<>();
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            bookings.addAll(rooms.reservationsOn(d));
        }
        return ReportBuilder.build(today, months, loans.all(), bookings, rooms.rooms(), id -> {
            try {
                return members.get(id).name();
            } catch (java.util.NoSuchElementException e) {
                return "(deleted member)";
            }
        });
    }

    // ----- time (demo) -----
    public LocalDate today() {
        return date.today();
    }

    public void advanceDays(long days) {
        date.advanceDays(days);
    }
}
