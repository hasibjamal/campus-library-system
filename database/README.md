# Database

The website stores everything in one **SQLite** file, `data/library.db`, created automatically on the
first start. SQLite needs no server and no installation: the database is a single file next to the app.

| File | What it is |
|---|---|
| [`schema.sql`](schema.sql) | All tables with a comment for every column. The app runs this file on every start (`CREATE TABLE IF NOT EXISTS`), so it is the one place the tables are defined. |
| [`seed.sql`](seed.sql) | The demo data (3 members, 3 study rooms, 5 catalogue sections, 6 books, the default lending rules) as SQL. The app adds the same data by itself to an empty database. |

## Tables

See the [ER diagram](../docs/database/ER-diagram.md) for the picture with every column and relationship.

| Table | Holds | Linked to |
|---|---|---|
| `members` | students and staff, their fine balance | – |
| `books` | titles with ISBN and number of copies | `sections` |
| `sections` | the catalogue tree (a section can sit inside another) | `sections` (parent) |
| `loans` | every reservation and loan, with its state, due date and fine | `members`, `books` |
| `holds` | waitlist entries for books that are out | `members`, `books` |
| `rooms` | study rooms | – |
| `room_reservations` | room bookings by the hour | `rooms`, `members` |
| `accounts` | website logins (password hashes only) | `members` (member accounts) |
| `settings` | one row with the lending rules | – |

## Looking inside

- **DB Browser for SQLite** (free, Windows/Mac/Linux): *Open Database* → `data/library.db`.
- **VS Code**: install the *SQLite Viewer* extension and click the file.
- **Command line**:

```bash
sqlite3 data/library.db ".tables"
sqlite3 data/library.db "SELECT id, title, copies FROM books;"
```

Stop the website before changing data by hand.

## Starting again

Stop the website and delete `data/library.db`; the next start creates a fresh database with the demo data.
To build one by hand instead:

```bash
sqlite3 data/library.db < database/schema.sql
sqlite3 data/library.db < database/seed.sql
```

To keep your data, use **Settings → Download backup** on the website (or `GET /api/backup`).
