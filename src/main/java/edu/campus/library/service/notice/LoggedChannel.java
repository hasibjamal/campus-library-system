package edu.campus.library.service.notice;

import edu.campus.library.domain.member.Member;
import edu.campus.library.service.NotificationChannel;

import java.time.LocalDate;
import java.util.function.Supplier;

/**
 * Decorator: wraps any {@link NotificationChannel} and writes each message it sends to the
 * {@link NoticeLog}. The wrapped channel does not know it is being recorded.
 */
public final class LoggedChannel implements NotificationChannel {
    private final NotificationChannel inner;
    private final NoticeLog log;
    private final Supplier<LocalDate> today;

    public LoggedChannel(NotificationChannel inner, NoticeLog log, Supplier<LocalDate> today) {
        this.inner = inner;
        this.log = log;
        this.today = today;
    }

    @Override
    public String name() {
        return inner.name();
    }

    @Override
    public void send(Member to, String subject, String body) {
        inner.send(to, subject, body);   // only logged when the real channel did not fail
        log.add(today.get(), inner.name(), to.id(), to.name(), subject, body);
    }
}
