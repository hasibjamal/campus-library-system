package edu.campus.library.service;

import edu.campus.library.domain.account.Account;
import edu.campus.library.domain.catalog.Section;
import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.room.Room;
import edu.campus.library.domain.room.RoomReservation;
import edu.campus.library.domain.settings.LibrarySettings;

import java.time.LocalDate;
import java.util.List;

/** Everything the library stores, taken at one moment. */
public record LibraryBackup(int format, LocalDate takenOn, List<Member> members, List<Loan> loans, List<Room> rooms,
                            List<RoomReservation> reservations, Section catalogue, List<Hold> holds,
                            List<Account> accounts, LibrarySettings settings) {
    public static final int FORMAT = 1;
}
