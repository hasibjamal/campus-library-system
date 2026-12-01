package edu.campus.library.service.auth;

import edu.campus.library.domain.account.Account;
import edu.campus.library.domain.account.Role;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

/** Login sessions for website accounts. Sessions live in memory and expire after a fixed time. */
public class AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Who is signed in: enough to decide what they may see. */
    public record Principal(String username, Role role, String memberId) {
        public boolean isLibrarian() {
            return role == Role.LIBRARIAN;
        }
    }

    private record Session(Principal who, Instant expires) {
    }

    private final BiFunction<String, String, Optional<Account>> checkPassword;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Duration lifetime;
    private final Clock clock;

    /** Sessions for the accounts stored by an {@link AccountService}. */
    public AuthService(AccountService accounts, Duration lifetime, Clock clock) {
        this(accounts::check, lifetime, clock);
    }

    /** Fixed librarian logins, username to hash from {@link PasswordHasher#hash(String)} (used by tests). */
    public AuthService(Map<String, String> passwordHashes, Duration lifetime, Clock clock) {
        this(fixed(Map.copyOf(passwordHashes), clock), lifetime, clock);
    }

    private AuthService(BiFunction<String, String, Optional<Account>> checkPassword, Duration lifetime, Clock clock) {
        this.checkPassword = checkPassword;
        this.lifetime = lifetime;
        this.clock = clock;
    }

    private static BiFunction<String, String, Optional<Account>> fixed(Map<String, String> hashes, Clock clock) {
        return (user, password) -> {
            String stored = hashes.get(Account.normalise(user));
            return stored != null && PasswordHasher.matches(password, stored)
                    ? Optional.of(new Account(user, stored, Role.LIBRARIAN, null,
                            java.time.LocalDate.ofInstant(clock.instant(), java.time.ZoneOffset.UTC)))
                    : Optional.empty();
        };
    }

    /** Returns a new session token if the username and password are right. */
    public Optional<String> login(String username, String password) {
        if (username == null || password == null) {
            return Optional.empty();
        }
        return checkPassword.apply(username, password).map(a -> {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            sessions.put(token, new Session(new Principal(a.username(), a.role(), a.memberId()),
                    clock.instant().plus(lifetime)));
            return token;
        });
    }

    /** Who is behind a token, or empty if the token is unknown or expired. */
    public Optional<Principal> sessionFor(String token) {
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
        return Optional.of(s.who());
    }

    /** The username behind a token, or empty if the token is unknown or expired. */
    public Optional<String> userFor(String token) {
        return sessionFor(token).map(Principal::username);
    }

    /** Ends every session of one user, e.g. after a password change or when the account is removed. */
    public void logoutEverywhere(String username) {
        String user = Account.normalise(username);
        sessions.values().removeIf(s -> s.who().username().equals(user));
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
