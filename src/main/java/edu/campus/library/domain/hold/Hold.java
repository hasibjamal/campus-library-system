package edu.campus.library.domain.hold;

import edu.campus.library.domain.Identifiable;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/** A reader waiting for a book that is on loan. Readers are served in the order they joined. */
public class Hold implements Identifiable, Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String bookId;
    private final String memberId;
    private final LocalDate joinedOn;
    private HoldStatus status = HoldStatus.WAITING;
    private LocalDate readyOn;

    public Hold(String id, String bookId, String memberId, LocalDate joinedOn) {
        this.id = Objects.requireNonNull(id);
        this.bookId = Objects.requireNonNull(bookId);
        this.memberId = Objects.requireNonNull(memberId);
        this.joinedOn = Objects.requireNonNull(joinedOn);
    }

    /** Rebuilds a stored hold. */
    public static Hold restore(String id, String bookId, String memberId, LocalDate joinedOn,
                               HoldStatus status, LocalDate readyOn) {
        Hold h = new Hold(id, bookId, memberId, joinedOn);
        h.status = Objects.requireNonNull(status);
        h.readyOn = readyOn;
        return h;
    }

    /** The book came back and is kept for this reader. */
    public void markReady(LocalDate today) {
        require(HoldStatus.WAITING, "mark ready");
        status = HoldStatus.READY;
        readyOn = today;
    }

    /** The reader borrowed or reserved the book. */
    public void fulfil() {
        if (!status.isOpen()) {
            throw new IllegalStateException("Cannot fulfil a hold that is " + status);
        }
        status = HoldStatus.FULFILLED;
    }

    public void cancel() {
        if (!status.isOpen()) {
            throw new IllegalStateException("Cannot cancel a hold that is " + status);
        }
        status = HoldStatus.CANCELLED;
    }

    private void require(HoldStatus expected, String action) {
        if (status != expected) {
            throw new IllegalStateException("Cannot " + action + " a hold that is " + status);
        }
    }

    @Override
    public String id() {
        return id;
    }

    public String bookId() {
        return bookId;
    }

    public String memberId() {
        return memberId;
    }

    public LocalDate joinedOn() {
        return joinedOn;
    }

    public HoldStatus status() {
        return status;
    }

    public LocalDate readyOn() {
        return readyOn;
    }

    @Override
    public String toString() {
        return id + " book=" + bookId + " member=" + memberId + " " + status;
    }
}
