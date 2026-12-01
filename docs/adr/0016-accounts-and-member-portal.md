# ADR-0016: Stored accounts, member sign-up and a member portal

## Status
Accepted (version 1.3). Extends ADR-0015.

## Context
Version 1.2 had one librarian login whose password came from an environment variable. The
committee asked for sign-up, and members wanted to see their own loans without going to the desk.
Letting anybody sign up as a librarian would hand over the whole library, so sign-up has to be
limited.

## Decision
- Logins are `Account` objects (username, PBKDF2 hash, role, member id) stored through the same
  `RepositoryFactory` as everything else (`accounts` table in SQLite).
- Two roles. **Librarian** accounts can do everything; only a librarian can create another one
  (Accounts page). **Member** accounts are created by the members themselves on the sign-in page,
  and only when the member id and e-mail match what the library has on file. One account per member.
- `LIBRARY_PASSWORD` is used once, to create the first librarian on a new database.
- The role travels in the session. A filter in `ApiServer` answers 403 to member sessions on every
  `/api/...` address except `/api/me/...`, where every call is limited to the member's own loans,
  reservations and waitlist entries.
- The website shows member accounts a separate portal page and never loads librarian data for them.
- The last librarian account cannot be removed. Changing a password ends the user's other sessions.

## Consequences
- Accounts are part of the data: backups and file/SQLite stores keep them.
- Members can reserve, renew and queue on their own, but all eligibility rules still run in the
  service layer, so the portal cannot bypass fines or loan limits.
- Sign-up depends on correct e-mails in the member records.
