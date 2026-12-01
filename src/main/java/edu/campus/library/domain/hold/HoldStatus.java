package edu.campus.library.domain.hold;

/** WAITING in the queue → READY when the book comes back → FULFILLED when collected; or CANCELLED. */
public enum HoldStatus {
    WAITING, READY, FULFILLED, CANCELLED;

    public boolean isOpen() {
        return this == WAITING || this == READY;
    }
}
