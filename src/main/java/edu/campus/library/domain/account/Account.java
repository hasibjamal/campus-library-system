package edu.campus.library.domain.account;

import edu.campus.library.domain.Identifiable;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A login for the website. The id is the username (lower case). Member accounts point at the
 * library member they belong to; librarian accounts do not.
 */
public final class Account implements Identifiable, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9._-]{3,30}");

    private final String username;
    private final String passwordHash;
    private final Role role;
    private final String memberId;
    private final LocalDate createdOn;

    public Account(String username, String passwordHash, Role role, String memberId, LocalDate createdOn) {
        this.username = normalise(username);
        if (!USERNAME.matcher(this.username).matches()) {
            throw new IllegalArgumentException("Username must be 3-30 letters, digits, dots, dashes or underscores");
        }
        this.passwordHash = Objects.requireNonNull(passwordHash);
        this.role = Objects.requireNonNull(role);
        if (role == Role.MEMBER && (memberId == null || memberId.isBlank())) {
            throw new IllegalArgumentException("A member account needs a member id");
        }
        this.memberId = role == Role.MEMBER ? memberId : null;
        this.createdOn = Objects.requireNonNull(createdOn);
    }

    /** Usernames are compared without case and surrounding spaces. */
    public static String normalise(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    public Account withPasswordHash(String newHash) {
        return new Account(username, newHash, role, memberId, createdOn);
    }

    @Override
    public String id() {
        return username;
    }

    public String username() {
        return username;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public Role role() {
        return role;
    }

    /** The member this login belongs to, or null for a librarian. */
    public String memberId() {
        return memberId;
    }

    public LocalDate createdOn() {
        return createdOn;
    }

    @Override
    public String toString() {
        return username + " (" + role + (memberId == null ? "" : " " + memberId) + ")";
    }
}
