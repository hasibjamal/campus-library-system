package edu.campus.library.service;

import edu.campus.library.domain.loan.Loan;
import edu.campus.library.domain.room.Room;
import edu.campus.library.domain.room.RoomReservation;
import edu.campus.library.service.LibraryReport.MonthAmount;
import edu.campus.library.service.LibraryReport.MonthCount;
import edu.campus.library.service.LibraryReport.Reader;
import edu.campus.library.service.LibraryReport.RoomUse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Turns loans and room bookings into the monthly figures of a {@link LibraryReport}. */
public final class ReportBuilder {
    public static final int MAX_MONTHS = 24;
    private static final int TOP_READERS = 5;

    private ReportBuilder() {
    }

    public static LibraryReport build(LocalDate today, int months, List<Loan> loans,
                                      List<RoomReservation> reservations, List<Room> rooms,
                                      Function<String, String> memberName) {
        if (months < 1 || months > MAX_MONTHS) {
            throw new IllegalArgumentException("months must be between 1 and " + MAX_MONTHS);
        }
        YearMonth last = YearMonth.from(today);
        YearMonth first = last.minusMonths(months - 1L);
        LocalDate from = first.atDay(1);

        Map<YearMonth, Integer> borrowed = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> fines = new LinkedHashMap<>();
        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            borrowed.put(m, 0);
            fines.put(m, BigDecimal.ZERO.setScale(2));
        }
        Map<String, Integer> perMember = new LinkedHashMap<>();
        for (Loan l : loans) {
            if (inPeriod(l.borrowedOn(), from, today)) {
                borrowed.merge(YearMonth.from(l.borrowedOn()), 1, Integer::sum);
                perMember.merge(l.memberId(), 1, Integer::sum);
            }
            if (inPeriod(l.returnedOn(), from, today) && l.fine().signum() > 0) {
                fines.merge(YearMonth.from(l.returnedOn()), l.fine(), BigDecimal::add);
            }
        }

        Map<String, int[]> perRoom = new LinkedHashMap<>();
        rooms.forEach(r -> perRoom.put(r.id(), new int[2]));
        for (RoomReservation r : reservations) {
            if (inPeriod(r.date(), from, today)) {
                int[] use = perRoom.computeIfAbsent(r.roomId(), k -> new int[2]);
                use[0]++;
                use[1] += r.endHour() - r.startHour();
            }
        }
        Map<String, String> roomNames = new LinkedHashMap<>();
        rooms.forEach(r -> roomNames.put(r.id(), r.name()));

        List<RoomUse> roomUse = new ArrayList<>();
        perRoom.forEach((id, use) -> roomUse.add(new RoomUse(id, roomNames.getOrDefault(id, id), use[0], use[1])));
        roomUse.sort(Comparator.comparingInt(RoomUse::hours).reversed().thenComparing(RoomUse::roomId));

        List<Reader> readers = perMember.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(TOP_READERS)
                .map(e -> new Reader(e.getKey(), memberName.apply(e.getKey()), e.getValue()))
                .toList();

        return new LibraryReport(from.toString(), today.toString(),
                borrowed.entrySet().stream().map(e -> new MonthCount(e.getKey().toString(), e.getValue())).toList(),
                fines.entrySet().stream().map(e -> new MonthAmount(e.getKey().toString(), e.getValue())).toList(),
                roomUse, readers);
    }

    private static boolean inPeriod(LocalDate day, LocalDate from, LocalDate to) {
        return day != null && !day.isBefore(from) && !day.isAfter(to);
    }
}
