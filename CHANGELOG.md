# Changelog

## Unreleased

### Added
- `database/schema.sql` is now the single definition of the tables (loaded by the app), with `database/seed.sql`
  demo data and `database/README.md`.
- ER diagram: `docs/database/ER-diagram.md` (PNG, SVG and Mermaid source).
- `.env` support (`.env.example`): `LIBRARY_PASSWORD`, `LIBRARY_PORT`, `LIBRARY_STORE`, `LIBRARY_DATA_DIR`.

### Changed
- The README moved to `docs/README.md` (GitHub still shows it on the repository page).

## 1.3.0

### Added
- **Accounts and sign-up**: logins are stored with the data. Members create their own account with their member
  ID and the e-mail on file; librarians add other librarians on the new Accounts page. Change password from the
  website (other sessions end). `LIBRARY_PASSWORD` only sets the first librarian on a new database (ADR-0016).
- **Member portal**: member accounts see their own loans, reservations, waitlists, fines and messages; they can
  renew, cancel a reservation, reserve a book on the shelf and join or leave waitlists. Member sessions get 403
  on every librarian endpoint.
- **Notices page**: every e-mail and SMS sent to members, recorded by a new `LoggedChannel` **Decorator**
  (pattern 14). Filter by channel or search.
- **ISBN and copies**: books have a validated, unique ISBN and 1-99 copies; availability, the waitlist and the
  loan rules count copies (`copiesFree`). Search and `GET /api/books/isbn/{isbn}` find books by ISBN.
- **Study rooms week calendar** (`GET /api/reservations?from=&to=`).
- **Settings page**: loan length, loan limit, fines and the unpaid-fine limit per reader type, stored in the
  database and applied to the next loan, return or check.
- **Activity log filters** (type, text, dates) and CSV export.
- **Backup and restore**: one JSON file with all data; checked before anything is replaced.

### Fixed
- `/api/notices` answered 500 because dates were not converted to text.

## 1.2.0

### Added
- Librarian sign-in: password hashed with PBKDF2, session cookie (HttpOnly, SameSite=Strict) or Bearer token,
  every API call except health and the API description needs it. Password from `LIBRARY_PASSWORD`;
  `--no-login` switches it off (ADR-0015).
- Waitlist: readers queue for a book that is out; when it comes back the first reader is told and the book is
  kept for them. New `HoldCheck` in the eligibility chain, `/api/holds` endpoints and a Waitlist dialog on the
  catalogue cards.
- Books can have a description and a cover picture; a details dialog shows them. Older SQLite files get the
  new columns automatically.
- Members and Loans tables: click a column to sort, 10 rows per page.
- Reports page and `GET /api/reports`: books lent and fines charged per month, busiest study rooms, top readers.
- OpenAPI 3 description at `/api/openapi.json` and an API reference page (`/api-docs.html`).
- Docker image and `docker compose` file; CI builds and smoke-tests the image.

### Changed
- `LibraryFacade` takes the waitlist service; `RepositoryFactory` has `holds()` in all three storage families.
- Activity log also shows cancelled reservations and waitlist changes.

### Fixed
- Browser tests updated for the sign-in screen.

## 1.1.0

### Added
- Book list: sort by title, author or year; filter by availability (`GET /api/books?sort=&order=&available=`).
- Members: search and filter by type; loan history per member; activate and deactivate members.
- Loans: list of loans due soon; search on the Loans page; overdue rows highlighted.
- CSV export of books and loans.
- Dashboard: books-by-section chart and most borrowed books.
- Website: pagination, result count and clear-filters button, remembered filters, member details window,
  printable return receipt, Undo inside the cancellation message, keyboard shortcuts (`?`), loading bar,
  favicon, better phone layout, accessibility improvements.
- Health check reports version, start time and uptime.
- Browser-level website tests (`web-tests/`) running in CI.

### Changed
- Names are limited to 100 characters, e-mails to 254, titles and authors to 200.
- CSV writing moved to its own class with unit tests.

### Fixed
- Unknown `/api/...` addresses now answer with a JSON error instead of an HTML page.
- Pages no longer overflow sideways on phones.

## 1.0.0
- Catalogue, members, loans with fines, overdue notices and study-room booking with undo.
- 13 design patterns, console app, REST API, SQLite database and website.
