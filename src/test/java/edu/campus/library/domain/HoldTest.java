package edu.campus.library.domain;

import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.hold.HoldStatus;
import org.junit.jupiter.api.Test;

import static edu.campus.library.TestFixtures.DAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HoldTest {

    @Test
    void waitingThenReadyThenFulfilled() {
        Hold h = new Hold("H-1", "B-1", "M-1", DAY);
        assertEquals(HoldStatus.WAITING, h.status());
        assertTrue(h.status().isOpen());
        h.markReady(DAY.plusDays(3));
        assertEquals(HoldStatus.READY, h.status());
        assertEquals(DAY.plusDays(3), h.readyOn());
        h.fulfil();
        assertEquals(HoldStatus.FULFILLED, h.status());
        assertFalse(h.status().isOpen());
    }

    @Test
    void illegalChangesAreRefused() {
        Hold h = new Hold("H-1", "B-1", "M-1", DAY);
        h.cancel();
        assertThrows(IllegalStateException.class, () -> h.markReady(DAY));
        assertThrows(IllegalStateException.class, h::fulfil);
        assertThrows(IllegalStateException.class, h::cancel);
        Hold ready = Hold.restore("H-2", "B-1", "M-2", DAY, HoldStatus.READY, DAY);
        assertThrows(IllegalStateException.class, () -> ready.markReady(DAY), "already ready");
        ready.cancel();
        assertEquals(HoldStatus.CANCELLED, ready.status());
    }
}
