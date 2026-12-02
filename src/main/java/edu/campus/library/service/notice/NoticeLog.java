package edu.campus.library.service.notice;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Every notice sent since the server started, so the desk can see who was told what and when. */
public class NoticeLog {
    private final List<Notice> notices = new ArrayList<>();

    public synchronized Notice add(LocalDate date, String channel, String memberId, String memberName,
                                   String subject, String body) {
        Notice n = new Notice(notices.size() + 1L, date, channel, memberId, memberName, subject, body);
        notices.add(n);
        return n;
    }

    /** Newest first. */
    public synchronized List<Notice> all() {
        return notices.stream().sorted(Comparator.comparingLong(Notice::number).reversed()).toList();
    }

    public List<Notice> forMember(String memberId) {
        return all().stream().filter(n -> n.memberId().equals(memberId)).toList();
    }
}
