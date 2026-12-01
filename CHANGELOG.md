# Changelog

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
