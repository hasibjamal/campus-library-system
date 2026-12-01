# Changelog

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
