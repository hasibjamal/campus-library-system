package edu.campus.library.service;

import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.room.Room;
import edu.campus.library.domain.room.RoomReservation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static edu.campus.library.TestFixtures.DAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReportBuilderTest {
    private static final List<Room> ROOMS = List.of(new Room("RM-1", "Study Room A", 4, false),
            new Room("RM-2", "Study Room B", 6, false));

    private static Loan borrowed(String id, String member, LocalDate on) {
        return Loan.restore(id, "B-1", member, on, on, on.plusDays(14), null, BigDecimal.ZERO, "BORROWED", 0);
    }

    private static Loan returned(String id, String member, LocalDate on, LocalDate back, String fine) {
        return Loan.restore(id, "B-1", member, on, on, on.plusDays(14), back, new BigDecimal(fine), "RETURNED", 0);
    }

    private static RoomReservation booking(String id, String room, LocalDate day, int from, int to) {
        return RoomReservation.builder().id(id).room(room).bookedBy("M-1").on(day).from(from).to(to).build();
    }

    @Test
    void countsLoansAndFinesPerMonth() {
        List<Loan> loans = List.of(
                borrowed("L-1", "M-1", DAY),                                          // September
                returned("L-2", "M-2", LocalDate.of(2026, 8, 3), LocalDate.of(2026, 8, 25), "1.50"),
                returned("L-3", "M-1", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 8, 20), "2.00"),
                borrowed("L-4", "M-3", LocalDate.of(2026, 4, 30)),                    // before the period
                Loan.restore("L-5", "B-2", "M-1", DAY, null, null, null, BigDecimal.ZERO, "RESERVED", 0));
        LibraryReport r = ReportBuilder.build(DAY, 3, loans, List.of(), ROOMS, id -> "Name of " + id);

        assertEquals("2026-07-01", r.from());
        assertEquals("2026-09-01", r.to());
        assertEquals(List.of("2026-07", "2026-08", "2026-09"), r.loansPerMonth().stream().map(LibraryReport.MonthCount::month).toList());
        assertEquals(List.of(1, 1, 1), r.loansPerMonth().stream().map(LibraryReport.MonthCount::count).toList());
        assertEquals(new BigDecimal("3.50"), r.finesPerMonth().get(1).amount());
        assertEquals(new BigDecimal("0.00"), r.finesPerMonth().get(2).amount());
        assertEquals("M-1", r.topReaders().get(0).memberId());
        assertEquals(2, r.topReaders().get(0).loans());
        assertEquals("Name of M-1", r.topReaders().get(0).name());
        assertEquals(2, r.topReaders().size(), "M-3 borrowed before the period");
    }

    @Test
    void roomsAreRankedByBookedHours() {
        List<RoomReservation> bookings = List.of(
                booking("R-1", "RM-1", DAY, 9, 10),
                booking("R-2", "RM-2", DAY, 9, 12),
                booking("R-3", "RM-2", DAY.minusDays(3), 14, 16),
                booking("R-4", "RM-1", DAY.plusDays(1), 9, 12));   // tomorrow is not counted yet
        LibraryReport r = ReportBuilder.build(DAY, 2, List.of(), bookings, ROOMS, id -> id);
        assertEquals("RM-2", r.busiestRooms().get(0).roomId());
        assertEquals(5, r.busiestRooms().get(0).hours());
        assertEquals(2, r.busiestRooms().get(0).bookings());
        assertEquals(1, r.busiestRooms().get(1).hours());
        assertEquals("Study Room A", r.busiestRooms().get(1).roomName());
    }

    @Test
    void periodMustBeSensible() {
        assertThrows(IllegalArgumentException.class, () -> ReportBuilder.build(DAY, 0, List.of(), List.of(), ROOMS, id -> id));
        assertThrows(IllegalArgumentException.class, () -> ReportBuilder.build(DAY, 25, List.of(), List.of(), ROOMS, id -> id));
    }
}
