package edu.campus.library.service.auth;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Librarian accounts and login sessions. Sessions live in memory and expire after a fixed time. */
public class AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private record Session(String username, Instant expires) {
    }

    private final Map<String, String> passwordHashes;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Duration lifetime;
    private final Clock clock;

    /** @param passwordHashes username to hash from {@link PasswordHasher#hash(String)} */
    public AuthService(Map<String, String> passwordHashes, Duration lifetime, Clock clock) {
        this.passwordHashes = Map.copyOf(passwordHashes);
        this.lifetime = lifetime;
        this.clock = clock;
    }

    /** Returns a new session token if the username and password are right. */
    public Optional<String> login(String username, String password) {
        String stored = username == null ? null : passwordHashes.get(username.trim().toLowerCase(java.util.Locale.ROOT));
        if (stored == null || !PasswordHasher.matches(password, stored)) {
            return Optional.empty();
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.put(token, new Session(username.trim().toLowerCase(java.util.Locale.ROOT), clock.instant().plus(lifetime)));
        return Optional.of(token);
    }

    /** The user behind a token, or empty if the token is unknown or expired. */
    public Optional<String> userFor(String token) {
        if (token == null) {
            return Optional.empty();
        }
        Session s = sessions.get(token);
        if (s == null) {
            return Optional.empty();
        }
        if (clock.instant().isAfter(s.expires())) {
            sessions.remove(token);
            return Optional.empty();
        }
        return Optional.of(s.username());
    }

    public void logout(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    public long sessionLifetimeSeconds() {
        return lifetime.toSeconds();
    }
}
