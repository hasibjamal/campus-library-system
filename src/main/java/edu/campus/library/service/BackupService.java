package edu.campus.library.service;

import edu.campus.library.domain.Identifiable;
import edu.campus.library.domain.Repository;
import edu.campus.library.domain.account.Account;
import edu.campus.library.domain.account.Role;
import edu.campus.library.domain.catalog.CatalogRepository;
import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.room.Room;
import edu.campus.library.domain.room.RoomReservation;
import edu.campus.library.domain.settings.LibrarySettings;
import edu.campus.library.service.command.CommandHistory;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Takes a full copy of the library's data and puts one back, replacing what is stored now. */
public class BackupService {
    private final Repository<Member> members;
    private final Repository<Loan> loans;
    private final Repository<Room> rooms;
    private final Repository<RoomReservation> reservations;
    private final CatalogRepository catalog;
    private final Repository<Hold> holds;
    private final Repository<Account> accounts;
    private final Repository<LibrarySettings> settings;
    private final IdGenerator ids;
    private final CommandHistory history;
    private final SimulatedDate date;

    public BackupService(Repository<Member> members, Repository<Loan> loans, Repository<Room> rooms,
                         Repository<RoomReservation> reservations, CatalogRepository catalog, Repository<Hold> holds,
                         Repository<Account> accounts, Repository<LibrarySettings> settings,
                         IdGenerator ids, CommandHistory history, SimulatedDate date) {
        this.members = members;
        this.loans = loans;
        this.rooms = rooms;
        this.reservations = reservations;
        this.catalog = catalog;
        this.holds = holds;
        this.accounts = accounts;
        this.settings = settings;
        this.ids = ids;
        this.history = history;
        this.date = date;
    }

    public LibraryBackup take() {
        return new LibraryBackup(LibraryBackup.FORMAT, date.today(), members.findAll(), loans.findAll(),
                rooms.findAll(), reservations.findAll(), catalog.loadRoot(), holds.findAll(), accounts.findAll(),
                settings.findById(LibrarySettings.ID).orElseGet(LibrarySettings::defaults));
    }

    /**
     * Replaces all stored data with the backup. Checked first, so a broken backup changes nothing.
     * A backup without accounts (taken on a server without sign-in) keeps the current accounts.
     */
    public void restore(LibraryBackup b) {
        check(b);
        replace(members, b.members());
        replace(loans, b.loans());
        replace(rooms, b.rooms());
        replace(reservations, b.reservations());
        replace(holds, b.holds());
        if (!b.accounts().isEmpty()) {
            replace(accounts, b.accounts());
        }
        settings.save(b.settings());
        catalog.saveRoot(b.catalogue());
        history.clear();
        long highest = Stream.of(
                        b.members().stream().map(Member::id), b.loans().stream().map(Loan::id),
                        b.reservations().stream().map(RoomReservation::id), b.holds().stream().map(Hold::id),
                        b.catalogue().books().map(x -> x.id()))
                .flatMap(s -> s)
                .mapToLong(BackupService::number)
                .max().orElse(0);
        ids.atLeast(highest + 1);
    }

    private static void check(LibraryBackup b) {
        if (b == null || b.format() != LibraryBackup.FORMAT) {
            throw new IllegalArgumentException("This is not a Campus Library backup (format " + LibraryBackup.FORMAT + ")");
        }
        if (b.catalogue() == null || b.settings() == null) {
            throw new IllegalArgumentException("The backup has no catalogue or settings");
        }
        unique("member", b.members());
        unique("loan", b.loans());
        unique("room", b.rooms());
        unique("room booking", b.reservations());
        unique("waitlist entry", b.holds());
        unique("account", b.accounts());
        Set<String> memberIds = new HashSet<>(b.members().stream().map(Member::id).toList());
        Set<String> bookIds = new HashSet<>(b.catalogue().books().map(x -> x.id()).toList());
        for (Loan l : b.loans()) {
            if (!memberIds.contains(l.memberId())) {
                throw new IllegalArgumentException("Loan " + l.id() + " belongs to unknown member " + l.memberId());
            }
        }
        for (Hold h : b.holds()) {
            if (!memberIds.contains(h.memberId()) || !bookIds.contains(h.bookId())) {
                throw new IllegalArgumentException("Waitlist entry " + h.id() + " points at an unknown member or book");
            }
        }
        if (!b.accounts().isEmpty() && b.accounts().stream().noneMatch(a -> a.role() == Role.LIBRARIAN)) {
            throw new IllegalArgumentException("The backup has accounts but no librarian; nobody could sign in");
        }
    }

    private static void unique(String what, List<? extends Identifiable> items) {
        Set<String> seen = new HashSet<>();
        for (Identifiable i : items) {
            if (i.id() == null || i.id().isBlank() || !seen.add(i.id())) {
                throw new IllegalArgumentException("The backup has a missing or repeated " + what + " id: " + i.id());
            }
        }
    }

    private static <T extends Identifiable> void replace(Repository<T> repo, List<T> items) {
        repo.findAll().forEach(x -> repo.deleteById(x.id()));
        items.forEach(repo::save);
    }

    private static long number(String id) {
        try {
            return Long.parseLong(id.substring(id.lastIndexOf('-') + 1));
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
            return 0;
        }
    }
}
