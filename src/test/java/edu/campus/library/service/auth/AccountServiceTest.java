package edu.campus.library.service.auth;

import edu.campus.library.domain.account.Account;
import edu.campus.library.domain.account.Role;
import edu.campus.library.domain.member.Member;
import edu.campus.library.infra.persistence.InMemoryRepository;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import static edu.campus.library.TestFixtures.DAY;
import static edu.campus.library.TestFixtures.student;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AccountServiceTest {
    private final Member aigerim = student("M-1");
    private final Map<String, Member> members = Map.of("M-1", aigerim);
    private final AccountService accounts = new AccountService(new InMemoryRepository<>(),
            id -> Optional.ofNullable(members.get(id)), () -> DAY);

    @Test
    void firstLibrarianIsCreatedOnce() {
        accounts.ensureLibrarian("librarian", "library123");
        accounts.ensureLibrarian("librarian", "other-password");
        assertTrue(accounts.check("Librarian ", "library123").isPresent(), "username ignores case and spaces");
        assertTrue(accounts.check("librarian", "other-password").isEmpty());
        assertTrue(accounts.get("librarian").passwordHash().startsWith("pbkdf2$"), "never stored in plain text");
    }

    @Test
    void memberSignsUpWithIdAndEmailOnFile() {
        Account a = accounts.signUpMember("aigerim", "reading-rocks", "m-1", aigerim.email().toUpperCase());
        assertEquals(Role.MEMBER, a.role());
        assertEquals("M-1", a.memberId());
        assertThrows(IllegalArgumentException.class, () -> accounts.signUpMember("x1x", "reading-rocks", "M-1", "wrong@campus.edu"));
        assertThrows(IllegalArgumentException.class, () -> accounts.signUpMember("x2x", "reading-rocks", "M-404", aigerim.email()));
        assertThrows(IllegalStateException.class, () -> accounts.signUpMember("another", "reading-rocks", "M-1", aigerim.email()),
                "one account per member");
        assertThrows(IllegalArgumentException.class, () -> accounts.createLibrarian("new.librarian", "short"));
        assertThrows(IllegalArgumentException.class, () -> accounts.createLibrarian("no spaces allowed", "long-enough"));
        assertThrows(IllegalStateException.class, () -> accounts.createLibrarian("aigerim", "long-enough"), "username taken");
    }

    @Test
    void inactiveMembersCannotSignUp() {
        aigerim.deactivate();
        assertThrows(IllegalStateException.class, () -> accounts.signUpMember("aigerim", "reading-rocks", "M-1", aigerim.email()));
    }

    @Test
    void passwordChangeNeedsTheOldPassword() {
        accounts.createLibrarian("dana", "first-password");
        assertThrows(IllegalArgumentException.class, () -> accounts.changePassword("dana", "wrong", "second-password"));
        accounts.changePassword("dana", "first-password", "second-password");
        assertTrue(accounts.check("dana", "second-password").isPresent());
        assertFalse(accounts.check("dana", "first-password").isPresent());
    }

    @Test
    void lastLibrarianStays() {
        accounts.ensureLibrarian("librarian", "library123");
        assertThrows(IllegalStateException.class, () -> accounts.remove("librarian"));
        accounts.createLibrarian("dana", "first-password");
        accounts.remove("librarian");
        assertEquals(1, accounts.all().size());
    }

    @Test
    void sessionsKnowTheRoleAndEndAfterPasswordChange() {
        accounts.signUpMember("aigerim", "reading-rocks", "M-1", aigerim.email());
        AuthService auth = new AuthService(accounts, Duration.ofHours(1), java.time.Clock.systemUTC());
        String token = auth.login("aigerim", "reading-rocks").orElseThrow();
        AuthService.Principal who = auth.sessionFor(token).orElseThrow();
        assertEquals(Role.MEMBER, who.role());
        assertEquals("M-1", who.memberId());
        assertFalse(who.isLibrarian());
        auth.logoutEverywhere("AIGERIM");
        assertTrue(auth.sessionFor(token).isEmpty());
    }
}
