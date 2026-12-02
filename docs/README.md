# Campus Library and Room Booking

A pattern-driven information system for a university library (Capstone, *Application Design Based on Patterns*, topic 1).

## Domain

The library has a **catalogue** organised as a tree of sections (Science → Computing → books).
**Members** are students or staff. A member can **reserve** a book and pick it up later, or **borrow** it at the desk.
Each loan moves through a lifecycle: *Reserved → Borrowed → (Overdue) → Returned*, or *Reserved → Cancelled*. A borrowed loan can be **renewed** once while it is not late.
Before a loan is opened the system checks that the member is active, has no large unpaid fines, is under the loan limit, and that the book is free.
A daily **overdue scan** flags late loans and sends **overdue notices** by e-mail and SMS.
On return, a **fine** is charged according to the reader type (students: 0.50/day, cap 20; staff: 0.25/day after 2 grace days, cap 10).
Members can also **book study rooms** (08:00–22:00, max 3 hours, no double booking). Some rooms are **staff-only**. Room bookings and cancellations can be **undone**.

## Website

| Dashboard | Catalogue |
|---|---|
| ![Dashboard](screenshots/dashboard.png) | ![Catalogue](screenshots/catalogue.png) |
| **Loans** | **Study rooms** |
| ![Loans](screenshots/loans.png) | ![Study rooms](screenshots/rooms.png) |
| **Member details** | **Dark mode** |
| ![Member details](screenshots/member-details.png) | ![Dark mode](screenshots/dashboard-dark.png) |
| **Reports** | **Waitlist** |
| ![Reports](screenshots/reports.png) | ![Waitlist](screenshots/waitlist.png) |
| **API reference** | **Member portal** |
| ![API reference](screenshots/api-reference.png) | ![Member portal](screenshots/member-portal.png) |
| **Notices** | **Study rooms, week view** |
| ![Notices](screenshots/notices.png) | ![Week view](screenshots/rooms-week.png) |
| **Settings and backup** | **Member sign-up** |
| ![Settings](screenshots/settings.png) | ![Sign-up](screenshots/sign-up.png) |

<img src="docs/screenshots/mobile.png" alt="Phone layout" width="260" align="right">

A web version of the system: **frontend** (HTML/CSS/JavaScript in `src/main/resources/public`), **backend** (Javalin REST API in `web/ApiServer`), **database** (SQLite file `data/library.db`), full **CRUD** for books and members, plus loans and room bookings.

```bash
mvn -q compile exec:java -Dexec.args=--web        # then open http://localhost:7070
```

In VS Code: Run and Debug → **Website (SQLite) - http://localhost:7070** → F5, then open the address in a browser.

**With Docker** (no Java or Maven needed on the computer):

```bash
docker compose up --build                     # then open http://localhost:7070
LIBRARY_PASSWORD=secret docker compose up -d  # your own password, running in the background
docker compose down                           # stop; the database stays in the library-data volume
```

Without Compose: `docker build -t campus-library .` then `docker run -p 7070:7070 -v library-data:/app/data campus-library`.

**Sign in** as `librarian` with password `library123`. **Members** click *Create your account* on the sign-in card and use their member ID and the e-mail the library has (for example `M-1` / `aigerim@campus.edu`); they get their own portal page. For a real deployment set your own password before the **first** start, in a `.env` file (below) or as `LIBRARY_PASSWORD=your-password` (Windows: `set LIBRARY_PASSWORD=your-password`). Accounts are saved in the database, so after that change the password from the website. Add `--no-login` to start without sign-in. Details: [ADR-0015](adr/0015-librarian-login.md).

### Settings (.env)

Copy [`.env.example`](../.env.example) to `.env` in the project folder and change what you need:

| Key | Default | Meaning |
|---|---|---|
| `LIBRARY_PASSWORD` | `library123` | password of the `librarian` account, used when the database is first created |
| `LIBRARY_PORT` | `7070` | port of the website |
| `LIBRARY_STORE` | `sqlite` | `sqlite`, `file` or `memory` |
| `LIBRARY_DATA_DIR` | `data` | folder for `library.db` |

Real environment variables win over `.env`, and options such as `--port=8080` win over both. `.env` is never committed. `docker compose` reads the same file.

### Database

SQLite, one file: `data/library.db`, created on the first start. All tables are defined in
[`database/schema.sql`](../database/schema.sql), with demo data in [`database/seed.sql`](../database/seed.sql);
[`database/README.md`](../database/README.md) explains how to open it, and the
[ER diagram](database/ER-diagram.md) shows every table and relationship.

![ER diagram](database/er-diagram.png)
API reference: [docs/API.md](API.md). Decision: [ADR-0013](adr/0013-website-javalin-sqlite.md).

| Committee checklist | Where |
|---|---|
| Working website | `http://localhost:7070` — sign-in and member sign-up, Dashboard, Catalogue (covers, ISBN, copies, waitlist), Members, Loans, Study rooms (day and week), Notices, Reports, Accounts, Settings (rules, backup), Activity, member portal; light and dark mode; works on phones |
| Frontend code | `src/main/resources/public/` (`index.html`, `app.js`, `styles.css`) |
| Backend code | `src/main/java/edu/campus/library/` (`web`, `service`, `domain`, `infra`) |
| API endpoints | `docs/API.md`, OpenAPI file `/api/openapi.json`, reference page `/api-docs.html` — tested over HTTP in `ApiServerTest` and `AuthApiTest`; website flows tested in `web-tests/` |
| Connected database | SQLite via JDBC: `infra/persistence/sqlite/`, file `data/library.db` |
| CRUD | books and members: create, list, edit, delete; loans and reservations: create, read, update state, delete |
| Live demo | see "Website demo" below |
| Deployment | `Dockerfile` + `docker-compose.yml`; CI builds the image and checks it answers |

### Website demo (about 12 minutes)
0. **Sign in** as `librarian` (wrong password first, to show the error).
1. **Dashboard**: live numbers, *Needs attention*, today's room bookings, books-by-section chart, most borrowed books. Press **?** to show the keyboard shortcuts; toggle **dark mode**.
2. **Catalogue**: search, filter by section and availability, **sort** by title or year, page through the results; **Add book**, **Edit**, **Delete**; **Export** the catalogue as CSV.
3. **Members**: search, register, edit; click a name to see the **loan history**; **Deactivate** a member and show that lending is refused.
4. **Lend** a book from its card, **Renew** it, press **+7d** a few times and run the **Overdue scan** (notices print in the server console; the row turns red), then **Return** → fine → **Receipt** → Print.
5. **Members**: the fine shows; **Pay** it.
6. **Study rooms**: a student is refused the staff-only room; book Study Room A; click the booking to cancel; **Undo** straight from the message.
7. **Waitlist**: on a book that is out, open **Waitlist** and add two members. Return the book → the first one gets a "ready" notice (server console), lending it to anyone else is refused, lending it to them works.
8. **Catalogue**: edit a book, add a description and a cover address; click the title to open its details.
9. **Members / Loans**: click column headers to sort; page through long lists.
10. **Reports**: switch between 3, 6 and 12 months. Then open **API reference** in the sidebar and press *Try it* on `/api/reports`.
11. **Accounts**: sign out, click *Create your account*, sign up as member `M-1` (`aigerim@campus.edu`) and sign in: the **member portal** shows only Aigerim's loans; reserve a book and join a waitlist from there. Sign back in as `librarian`: the new account is on the **Accounts** page.
12. **Catalogue**: give a book an ISBN and 2 copies; lend it twice and see *Available · 1/2* then *On loan*.
13. **Settings**: change the student loan length to 7 days, lend a book and show the new due date; **Download backup**, delete a book, **Restore from file** and the book is back.
14. **Notices** after an overdue scan; **Study rooms → Week**; **Activity** filtered to *Returned* and exported as CSV.
15. Stop and restart the server: everything is still there (SQLite).

## How to run (console)

Requirements: Java 17+, Maven 3.9+.

```bash
mvn verify                                        # tests + ArchUnit rules + 60% coverage gate
mvn -q compile exec:java                          # run with the in-memory store
mvn -q compile exec:java -Dexec.args=--store=file # run with the file store (./data)
```

In VS Code press **F5** and pick *App (in-memory store)* or *App (file store)*.

### Demo script (main use case + extension point)

| Step | Menu input | What it shows |
|------|-----------|---------------|
| 1 | `1` | Catalogue tree (Composite + Visitor) |
| 2 | `6`, `M-1`, `B-1` | Borrow passes the eligibility chain |
| 3 | `6`, `M-2`, `B-1` | Refused: book already on loan (Chain) |
| 4 | `18`, `20` then `11` | Advance 20 days, overdue scan → e-mail **and** SMS notice (Observer, extension point) |
| 5 | `9`, `L-1000` | Return → fine 3.00 (State + Strategy) |
| 6 | `14`, `M-1`, `RM-3`, … | Student refused staff-only room (Proxy) |
| 7 | `14`, `M-1`, `RM-1`, ``, `10`, `12`, `study` | Room booked (Builder + Command) |
| 8 | `17` | Undo the booking (Command) |
| 9 | `20`, `csv`, path | Import books from CSV (Template Method) |

Demo data: members `M-1`, `M-2` (students), `M-3` (staff); books `B-1`…`B-6`; rooms `RM-1`, `RM-2`, `RM-3` (staff only).

## Architecture

Four layers. Dependencies point inward; the rules are enforced by `ArchitectureTest` (ArchUnit).
`App` is the only composition root: it creates every concrete class and wires them together.

```mermaid
flowchart TB
    App["App (composition root)"]
    subgraph UI["ui"]
        Console[ConsoleMenu]
    end
    subgraph Infra["infra"]
        RF["RepositoryFactory<br/>InMemory / File"]
        Ch["EmailChannel (adapter), SmsChannel"]
    end
    subgraph Service["service"]
        Facade[LibraryFacade]
        LoanS[LoanService]
        Chain[EligibilityCheck chain]
        Events[LoanEvents]
        Proxy[AccessControlledRoomBooking]
        RoomS[RoomBookingService]
        Cmd[CommandHistory]
    end
    subgraph Domain["domain"]
        Loan["Loan + LoanState"]
        Fine[FineStrategy]
        Cat["Section / Book + CatalogVisitor"]
        Res["RoomReservation.Builder"]
        Repo["Repository&lt;T&gt;"]
    end
    App --> Console & RF & Ch & Facade
    Console --> Facade
    Facade --> LoanS & Proxy & Cmd
    Proxy --> RoomS
    LoanS --> Chain & Events & Loan & Fine & Repo
    RF -. implements .-> Repo
    Ch -. implements .-> Service
    Cat --- Repo
    Res --- Repo
```

| Package | Contents | May depend on |
|---------|----------|---------------|
| `domain` | Entities and domain rules, `Repository` interface | nothing else |
| `service` | Use cases, `NotificationChannel` port | domain |
| `infra` | Repository implementations, notification channels | service, domain |
| `ui` | Console menu | service, domain (for display) |
| `web` | REST API and website (Javalin) | service, domain (for display) |
| root | `App` — composition root | everything |

## Patterns

14 patterns (2 creational, 5 structural, 7 behavioral) and 2 rejected. Details, classes and tests: [docs/PATTERN_REGISTER.md](PATTERN_REGISTER.md). Decisions: [docs/adr](adr).

## Extension points (Open/Closed)

| To add… | Write a new class implementing | Then register it in |
|---------|-------------------------------|---------------------|
| A notification channel (Telegram, push) | `service.NotificationChannel` | `App.build` (channel list) |
| A fine rule (amnesty, per-book-type) | `domain.fine.FineStrategy` | `App.build` (`FinePolicy` map) |
| A catalogue report (CSV export, statistics) | `domain.catalog.CatalogVisitor<R>` | call `catalog.report(new …)` |
| A loan eligibility rule | extend `service.eligibility.EligibilityCheck` | `App.build` (chain) |
| An undoable room action | `service.command.Command` | `LibraryFacade` |
| An import format (JSON, MARC) | extend `service.importing.CatalogImporter` | `App.build` (importer list) |
| A mail provider | adapter implementing `service.NotificationChannel` | `App.build` |
| A storage technology (SQLite) | `infra.persistence.RepositoryFactory` | `App.main` |

`SmsChannel` and `AuthorIndexReport` were added this way, as new classes only.

## Persistence

`Repository<T>` (domain) has three implementations: `InMemoryRepository`, `FileRepository` (Java serialization, one file per aggregate in `./data`, atomic writes) and the SQLite JDBC repositories (`data/library.db`, used by the website).
The family is chosen once in `App.main` via `RepositoryFactory`; services never change. `LoanServiceTest.sameServicesWorkUnchangedOnFileRepositories` proves it.

## Libraries

| Library | Scope | Why |
|---------|-------|-----|
| JUnit 5 | test | unit tests |
| ArchUnit | test | layer rules |
| JaCoCo (plugin) | build | coverage gate ≥ 60% |
| Javalin | runtime | small HTTP server for the REST API and website (ADR-0013) |
| Jackson | runtime | JSON for the API |
| sqlite-jdbc | runtime | SQLite database driver |
| slf4j-simple | runtime | logging for Javalin |
| exec-maven-plugin | build | `mvn exec:java` |

No library implements a pattern for us.

## Team

| Student | GitHub handle | Reflection |
|---------|---------------|------------|
| _hasibmuslim_ | _@handle_ | `docs/reflection-<handle>.md` |
