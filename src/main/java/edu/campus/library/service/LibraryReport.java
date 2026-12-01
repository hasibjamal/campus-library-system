package edu.campus.library.service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Figures for the reports page, covering the last few calendar months up to today.
 *
 * @param from           first day counted (the 1st of the oldest month)
 * @param to             last day counted (today)
 * @param loansPerMonth  books picked up in each month, oldest month first
 * @param finesPerMonth  fines charged at return in each month, oldest month first
 * @param busiestRooms   booked hours per room in the period, busiest first
 * @param topReaders     the five members who borrowed most in the period
 */
public record LibraryReport(String from, String to, List<MonthCount> loansPerMonth, List<MonthAmount> finesPerMonth,
                            List<RoomUse> busiestRooms, List<Reader> topReaders) {

    /** month is written as yyyy-MM. */
    public record MonthCount(String month, int count) {
    }

    public record MonthAmount(String month, BigDecimal amount) {
    }

    public record RoomUse(String roomId, String roomName, int bookings, int hours) {
    }

    public record Reader(String memberId, String name, int loans) {
    }
}
