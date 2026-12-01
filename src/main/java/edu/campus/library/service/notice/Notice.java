package edu.campus.library.service.notice;

import java.time.LocalDate;

/** One message the library sent to a member, through one channel. */
public record Notice(long number, LocalDate date, String channel, String memberId, String memberName,
                     String subject, String body) {
}
