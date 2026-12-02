package edu.campus.library.service.auth;

import edu.campus.library.domain.Repository;
import edu.campus.library.domain.account.Account;
import edu.campus.library.domain.account.Role;
import edu.campus.library.domain.member.Member;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/** Creates and changes website logins. Passwords are only ever stored as PBKDF2 hashes. */
public class AccountService {
    public static final int MIN_PASSWORD = 8;
    private static final int MAX_PASSWORD = 128;

    private final Repository<Account> accounts;
    private final Function<String, Optional<Member>> members;
    private final Supplier<LocalDate> today;

    /**
     * @param members finds a library member by id (used when a member signs up)
     * @param today   the library's current date
     */
    public AccountService(Repository<Account> accounts, Function<String, Optional<Member>> members,
                          Supplier<LocalDate> today) {
        this.accounts = accounts;
        this.members = members;
        this.today = today;
    }

    public Optional<Account> find(String username) {
        return accounts.findById(Account.normalise(username));
    }

    public Account get(String username) {
        return find(username).orElseThrow(() -> new NoSuchElementException("No account " + Account.normalise(username)));
    }

    public List<Account> all() {
        return accounts.findAll().stream().sorted(Comparator.comparing(Account::username)).toList();
    }

    /** Creates the first librarian when there is no librarian account yet (first start of a new database). */
    public void ensureLibrarian(String username, String password) {
        boolean none = accounts.findAll().stream().noneMatch(a -> a.role() == Role.LIBRARIAN);
        if (none && find(username).isEmpty()) {
            accounts.save(new Account(username, PasswordHasher.hash(password), Role.LIBRARIAN, null, today.get()));
        }
    }

    /**
     * Self sign-up for a library member. The member id and the e-mail the library has on file must
     * match, so nobody can open an account for someone else.
     */
    public Account signUpMember(String username, String password, String memberId, String email) {
        checkPassword(password);
        Member m = members.apply(memberId == null ? "" : memberId.trim().toUpperCase(Locale.ROOT))
                .filter(x -> email != null && x.email().equalsIgnoreCase(email.trim()))
                .orElseThrow(() -> new IllegalArgumentException("Member id and e-mail do not match our records"));
        if (!m.isActive()) {
            throw new IllegalStateException("Member " + m.id() + " is not active; ask at the desk");
        }
        if (accounts.findAll().stream().anyMatch(a -> m.id().equals(a.memberId()))) {
            throw new IllegalStateException("Member " + m.id() + " already has an account");
        }
        return create(new Account(username, PasswordHasher.hash(password), Role.MEMBER, m.id(), today.get()));
    }

    /** A librarian adds another librarian. */
    public Account createLibrarian(String username, String password) {
        checkPassword(password);
        return create(new Account(username, PasswordHasher.hash(password), Role.LIBRARIAN, null, today.get()));
    }

    public Account changePassword(String username, String oldPassword, String newPassword) {
        Account a = get(username);
        if (!PasswordHasher.matches(oldPassword, a.passwordHash())) {
            throw new IllegalArgumentException("The current password is wrong");
        }
        checkPassword(newPassword);
        return accounts.save(a.withPasswordHash(PasswordHasher.hash(newPassword)));
    }

    /** Removes a login. The last librarian cannot be removed, or nobody could run the library. */
    public void remove(String username) {
        Account a = get(username);
        if (a.role() == Role.LIBRARIAN
                && accounts.findAll().stream().filter(x -> x.role() == Role.LIBRARIAN).count() == 1) {
            throw new IllegalStateException("The last librarian account cannot be removed");
        }
        accounts.deleteById(a.id());
    }

    /** The account if the password is right. */
    public Optional<Account> check(String username, String password) {
        return find(username).filter(a -> PasswordHasher.matches(password, a.passwordHash()));
    }

    private Account create(Account a) {
        if (accounts.findById(a.id()).isPresent()) {
            throw new IllegalStateException("The username " + a.username() + " is taken");
        }
        return accounts.save(a);
    }

    private static void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD + " characters");
        }
        if (password.length() > MAX_PASSWORD) {
            throw new IllegalArgumentException("Password is too long");
        }
    }
}
