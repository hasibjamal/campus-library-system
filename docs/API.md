# REST API

Base URL: `http://localhost:7070`. JSON in and out; dates are `YYYY-MM-DD`.
Errors return `{"status": <code>, "error": "<message>"}`.
A machine-readable description of every endpoint (OpenAPI 3) is served at `/api/openapi.json`, and the website shows it as a readable reference at `/api-docs.html` (sidebar → **API reference**), with a *Try it* button for simple GET calls.

| Status | Meaning |
|--------|---------|
| 200 / 201 / 204 | OK / created / deleted |
| 400 | invalid input (missing field, bad date, bad JSON, rule like "max 3 hours") |
| 401 | not signed in, or the session ended |
| 403 | not allowed (staff-only room, inactive member) |
| 404 | id not found, or no such API address |
| 409 | conflict with a business rule (book on loan, loan limit, unpaid fines, illegal loan state, double booking) |

## Sign-in
Every `/api/...` address except the ones below needs a signed-in librarian: the `LIBSESSION` cookie the website gets at sign-in, or the header `Authorization: Bearer <token>`.

| Method | Path | Body | Notes |
|---|---|---|---|
| POST | `/api/auth/login` | `{"username":"librarian","password":"…"}` | returns `{"username","token"}` and sets the cookie; 401 on a wrong password |
| POST | `/api/auth/logout` | – | ends the session |
| GET | `/api/auth/me` | – | `{"username","loginRequired"}`, or 401 when signed out |
| POST | `/api/auth/signup` | `{"username":"aigerim","password":"…","memberId":"M-1","email":"aigerim@campus.edu"}` | member sign-up; member id and e-mail must match the records; one account per member |
| POST | `/api/auth/password` | `{"oldPassword":"…","newPassword":"…"}` | ends your other sessions and returns a fresh token |
| GET | `/api/health`, `/api/openapi.json` | – | always public |

Member accounts get **403** everywhere except `/api/me/...`.

## Accounts (librarians)
| Method | Path | Body | Notes |
|---|---|---|---|
| GET | `/api/accounts` | – | every login with role, member id and creation date (never the password hash) |
| POST | `/api/accounts` | `{"username":"dana","password":"…"}` | adds a librarian |
| DELETE | `/api/accounts/{username}` | – | signs the user out; 409 for the last librarian |

## Member portal (member accounts)
| Method | Path | Body | Notes |
|---|---|---|---|
| GET | `/api/me` | – | `member`, `loans`, `holds`, `notices`, `today` for the signed-in member |
| GET | `/api/me/books?q=&available=` | – | browse the catalogue |
| POST | `/api/me/reservations` | `{"bookId":"B-1"}` | reserve a book on the shelf for yourself |
| POST | `/api/me/loans/{id}/renew` · `/cancel` | – | only your own loans (404 otherwise) |
| POST | `/api/me/holds` · DELETE `/api/me/holds/{id}` | `{"bookId":"B-2"}` | join or leave a waitlist |

## Settings (librarians)
| Method | Path | Body | Notes |
|---|---|---|---|
| GET | `/api/settings` | – | `student` and `staff` rules (`loanDays`, `maxLoans`, `finePerDay`, `graceDays`, `fineCap`) and `fineLimit` |
| PUT | `/api/settings` | the same shape | every field required; applies to the next loan, renewal, return and eligibility check |
| POST | `/api/settings/reset` | – | back to the defaults (14/28 days, 3/10 books, 0.50/0.25 per day, limit 5.00) |

## Backup (librarians)
| Method | Path | Body | Notes |
|---|---|---|---|
| GET | `/api/backup` | – | downloads `campus-library-backup-<date>.json` with every member, loan, book, room, booking, waitlist entry, account (password **hashes**) and the settings; keep it somewhere safe |
| POST | `/api/restore` | the backup file | replaces all data; the file is checked first (format, unique ids, loans and holds pointing at real members and books, at least one librarian), so a broken file changes nothing; the undo history is cleared |

## Notices
| Method | Path | Notes |
|---|---|---|
| GET | `/api/notices?memberId=&channel=email\|sms` | every message sent to members, newest first (recorded by the `LoggedChannel` decorator) |

## Books (CRUD)
| Method | Path | Body | Notes |
|---|---|---|---|
| GET | `/api/books?q=&sort=&order=&available=` | – | list; `q` searches title, author, section; `sort=id\|title\|author\|year`, `order=asc\|desc`, `available=true\|false`; each book also has `waitlist` (readers waiting), `description`, `coverUrl`, `isbn`, `copies` and `copiesFree`; `q` also matches part of an ISBN |
| GET | `/api/books/{id}` | – | one book |
| GET | `/api/books/isbn/{isbn}` | – | find by ISBN, dashes allowed |
| POST | `/api/books` | `{"section":"Science/Computing","title":"…","author":"…","year":2020,"description":"…","coverUrl":"https://…"}` | missing sections are created; `description` (≤ 1000 characters), `coverUrl` (http/https), `isbn` (valid check digit, unique) and `copies` (1–99, default 1) are optional |
| PUT | `/api/books/{id}` | `{"title":"…","author":"…","year":2021}` | add `description` / `coverUrl` / `isbn` / `copies` to change them; leave them out to keep them; copies cannot go below the number out (409) |
| DELETE | `/api/books/{id}` | – | 409 if reserved or on loan |
| POST | `/api/books/import?format=csv\|tsv` | file content as text | Template Method importers |
| GET | `/api/catalogue/tree` | – | text tree (Visitor) |
| GET | `/api/catalogue/authors` | – | author index (Visitor) |
| GET | `/api/export/books.csv` | – | catalogue as a CSV download |

## Members (CRUD)
| Method | Path | Body | Notes |
|---|---|---|---|
| GET | `/api/members?q=&type=` | – | includes fine balance and active loans; `q` searches name, e-mail, id; `type=student\|staff` |
| GET | `/api/members/{id}` | – | |
| POST | `/api/members` | `{"name":"…","email":"…","type":"STUDENT\|STAFF"}` | |
| PUT | `/api/members/{id}` | `{"name":"…","email":"…"}` | |
| GET | `/api/members/{id}/loans` | – | the member's loan history, newest first |
| PUT | `/api/members/{id}/active` | `{"active":false}` | inactive members cannot borrow (409) or book rooms (403) |
| DELETE | `/api/members/{id}` | – | 409 with active loans or unpaid fines |
| POST | `/api/members/{id}/payments` | `{"amount":"3.00"}` | pay fines |

## Loans (create, read, update via state transitions)
| Method | Path | Body | Notes |
|---|---|---|---|
| GET | `/api/loans?memberId=&state=` | – | newest first |
| GET | `/api/loans/due?days=3` | – | overdue loans and loans due within `days`, earliest first |
| GET | `/api/loans/{id}` | – | includes `daysLate` |
| POST | `/api/loans` | `{"memberId":"M-1","bookId":"B-1","reserveOnly":false}` | eligibility chain decides |
| POST | `/api/loans/{id}/pickup` | – | RESERVED → BORROWED |
| POST | `/api/loans/{id}/renew` | – | once, not when late |
| POST | `/api/loans/{id}/return` | – | fine by reader type (Strategy) |
| POST | `/api/loans/{id}/cancel` | – | RESERVED → CANCELLED |
| POST | `/api/loans/overdue-scan` | – | flags late loans, sends notices (Observer) |
| GET | `/api/export/loans.csv` | – | all loans as a CSV download |

## Waitlist (holds on books that are out)
| Method | Path | Body | Notes |
|---|---|---|---|
| GET | `/api/holds?bookId=` | – | open holds on a book in queue order; each has `status` (WAITING, READY) and `position` |
| GET | `/api/holds?memberId=` | – | every hold of a member, including FULFILLED and CANCELLED |
| POST | `/api/holds` | `{"memberId":"M-2","bookId":"B-1"}` | 409 if the book is on the shelf with nobody waiting, the member already has it, or is already waiting |
| DELETE | `/api/holds/{id}` | – | leave the queue; if the hold was READY the book goes to the next reader |

When a book comes back (or a reservation is cancelled) the first waiting reader's hold becomes READY, they get a "your book is ready" notice, and the book can only be lent to them (409 for anyone else) until they borrow it or leave the queue.

## Reports
| Method | Path | Notes |
|---|---|---|
| GET | `/api/reports?months=6` | `loansPerMonth`, `finesPerMonth`, `busiestRooms` (booked hours), `topReaders` (top 5) for the last 1–24 calendar months up to today |

## Rooms and reservations
| Method | Path | Body | Notes |
|---|---|---|---|
| GET | `/api/rooms` | – | |
| GET | `/api/reservations?date=` | – | default today |
| GET | `/api/reservations?from=&to=` | – | a range of days (default a week, at most 31 days), ordered by day and hour |
| POST | `/api/reservations` | `{"memberId":"M-1","roomId":"RM-1","date":"2026-12-01","from":10,"to":12,"purpose":"…"}` | Builder + Proxy + Command |
| DELETE | `/api/reservations/{id}` | – | undoable |
| POST | `/api/undo` | – | undo last booking/cancellation |
| GET | `/api/undo` | – | undo history |

## Other
| Method | Path | Notes |
|---|---|---|
| GET | `/api/health` | status, store, today, version, start time, uptime |
| GET | `/api/stats` | dashboard numbers: books, available, members, borrowed, reserved, overdue, due soon, fines owed, room bookings today |
| GET | `/api/stats/sections` | total and available books per top-level section |
| GET | `/api/stats/popular?limit=5` | most borrowed books |
| GET | `/api/activity?type=&q=&from=&to=` | activity log (`date TYPE details`), filtered by event type, text and date range |
| GET | `/api/export/activity.csv` | the same lines (same filters) as a CSV download |
| GET | `/api/clock` · POST `/api/clock/advance` `{"days":7}` | simulated date for demos |

Try it from a terminal:

```bash
TOKEN=$(curl -s -X POST localhost:7070/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"librarian","password":"library123"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')
curl -H "Authorization: Bearer $TOKEN" localhost:7070/api/books
```
