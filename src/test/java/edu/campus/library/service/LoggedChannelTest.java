package edu.campus.library.service;

import edu.campus.library.domain.member.Member;
import edu.campus.library.service.notice.LoggedChannel;
import edu.campus.library.service.notice.NoticeLog;
import org.junit.jupiter.api.Test;

import static edu.campus.library.TestFixtures.DAY;
import static edu.campus.library.TestFixtures.student;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoggedChannelTest {
    private final NoticeLog log = new NoticeLog();

    @Test
    void decoratorPassesTheMessageOnAndRecordsIt() {
        RecordingChannel real = new RecordingChannel();
        NotificationChannel logged = new LoggedChannel(real, log, () -> DAY);
        Member m = student("M-1");
        logged.send(m, "Overdue", "Please return the book");
        logged.send(student("M-2"), "Your book is ready", "Collect it at the desk");

        assertEquals(2, real.sent.size(), "the real channel still sends");
        assertEquals(real.name(), logged.name());
        assertEquals("Your book is ready", log.all().get(0).subject(), "newest first");
        assertEquals(1, log.forMember("M-1").size());
        assertEquals(DAY, log.forMember("M-1").get(0).date());
    }

    @Test
    void failedSendIsNotRecorded() {
        NotificationChannel broken = new NotificationChannel() {
            @Override
            public String name() {
                return "BROKEN";
            }

            @Override
            public void send(Member to, String subject, String body) {
                throw new IllegalStateException("mail server down");
            }
        };
        NotificationChannel logged = new LoggedChannel(broken, log, () -> DAY);
        assertThrows(IllegalStateException.class, () -> logged.send(student("M-1"), "s", "b"));
        assertTrue(log.all().isEmpty());
    }
}
