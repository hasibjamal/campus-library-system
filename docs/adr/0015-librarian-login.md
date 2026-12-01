# ADR-0015: Librarian login with sessions

Status: accepted · Date: week 14

## Context
The website changes real data (loans, fines, members). Anyone who could open the page could do everything. A university system needs at least a librarian login.

## Options
- (A) No login (demo only).
- (B) HTTP Basic authentication: the browser asks for a password; simple, but no proper sign-out and the password is sent with every request.
- (C) A sign-in form that creates a server session (random token in an HttpOnly cookie).
- (D) A full identity provider (OAuth/Keycloak): far too much for a campus desk.

## Decision
C.
- Passwords are stored only as salted PBKDF2-HMAC-SHA256 hashes (`PasswordHasher`), compared in constant time.
- `AuthService` creates 256-bit random session tokens that expire after 8 hours; sign-out deletes the session.
- The cookie is `HttpOnly` (scripts cannot read it) and `SameSite=Strict` (other sites cannot send it).
- Every `/api` call except login and health needs a session; API clients may send `Authorization: Bearer <token>`.
- The account is `librarian`; the password comes from the `LIBRARY_PASSWORD` environment variable (default `library123` for demos). `--no-login` switches login off.

## Consequences
- Sessions are in memory: restarting the server signs everyone out.
- Only one role (librarian). Readers do not log in; a reader portal would need roles.
- Over plain HTTP the cookie can be read on the network; a real deployment must use HTTPS.
