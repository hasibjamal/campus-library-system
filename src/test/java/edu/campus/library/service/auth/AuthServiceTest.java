package edu.campus.library.service.auth;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    /** A clock the test can move forward. */
    static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-09-01T09:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void hashesAreSaltedAndVerifiable() {
        String a = PasswordHasher.hash("secret");
        String b = PasswordHasher.hash("secret");
        assertNotEquals(a, b, "a random salt makes every hash different");
        assertTrue(a.startsWith("pbkdf2$120000$"));
        assertTrue(PasswordHasher.matches("secret", a));
        assertFalse(PasswordHasher.matches("Secret", a));
        assertFalse(PasswordHasher.matches("secret", "plain-text"));
        assertFalse(PasswordHasher.matches(null, a));
    }

    @Test
    void loginGivesASessionUntilLogoutOrExpiry() {
        TestClock clock = new TestClock();
        AuthService auth = new AuthService(Map.of("librarian", PasswordHasher.hash("library123")), Duration.ofHours(8), clock);
        assertTrue(auth.login("librarian", "wrong").isEmpty());
        assertTrue(auth.login("nobody", "library123").isEmpty());

        String token = auth.login(" Librarian ", "library123").orElseThrow();
        assertEquals("librarian", auth.userFor(token).orElseThrow());
        assertTrue(auth.userFor("made-up").isEmpty());

        clock.now = clock.now.plus(Duration.ofHours(7));
        assertTrue(auth.userFor(token).isPresent());
        clock.now = clock.now.plus(Duration.ofHours(2));
        assertTrue(auth.userFor(token).isEmpty(), "expired after 8 hours");

        String second = auth.login("librarian", "library123").orElseThrow();
        auth.logout(second);
        assertTrue(auth.userFor(second).isEmpty());
        assertEquals(8 * 3600, auth.sessionLifetimeSeconds());
    }
}
