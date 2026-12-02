# ER diagram

The Campus Library database has nine tables. The picture below is generated from the Mermaid source
further down (GitHub draws that source too). The columns match [`database/schema.sql`](../../database/schema.sql).

![ER diagram of the Campus Library database](er-diagram.png)

[Open as SVG](er-diagram.svg) to zoom without blur.

## Relationships

| From | To | Kind | Meaning |
|---|---|---|---|
| `members` | `loans` | one to many | a member has any number of loans and reservations over time |
| `books` | `loans` | one to many | a book is lent many times; at most `copies` loans are open at once |
| `members` | `holds` | one to many | a member can wait for several books |
| `books` | `holds` | one to many | the waitlist of a book, in `joined_on` order |
| `sections` | `books` | one to many | each book sits in one catalogue section |
| `sections` | `sections` | one to many | sections inside sections (`parent_id`), the Composite pattern |
| `members` | `room_reservations` | one to many | a member books study rooms |
| `rooms` | `room_reservations` | one to many | a room has many bookings, never overlapping |
| `members` | `accounts` | one to zero or one | a member may have one website login; librarian accounts have no member |
| `settings` | – | single row | the lending rules, id `library` |

The links are kept by the program rather than by `FOREIGN KEY` constraints: a loan's history must
stay readable after the book or the member has been removed, and the catalogue is saved as a whole
tree. The service layer checks every reference before it writes (for example, a loan needs an active
member and a free copy, and a restored backup is refused if a loan points at an unknown member).

## Mermaid source

```mermaid
erDiagram
    MEMBERS ||--o{ LOANS : "borrows / reserves"
    BOOKS ||--o{ LOANS : "is lent in"
    MEMBERS ||--o{ HOLDS : "waits in"
    BOOKS ||--o{ HOLDS : "has waitlist"
    SECTIONS ||--o{ BOOKS : contains
    SECTIONS ||--o{ SECTIONS : "parent of"
    MEMBERS ||--o{ ROOM_RESERVATIONS : books
    ROOMS ||--o{ ROOM_RESERVATIONS : "is booked in"
    MEMBERS |o--o| ACCOUNTS : "signs in with"

    MEMBERS {
        TEXT id PK "M-1"
        TEXT name
        TEXT email
        TEXT type "STUDENT or STAFF"
        INTEGER active "0 or 1"
        TEXT fine_balance "e.g. 1.50"
    }
    BOOKS {
        TEXT id PK "B-1"
        INTEGER section_id FK
        TEXT title
        TEXT author
        INTEGER year
        INTEGER position
        TEXT description
        TEXT cover_url
        TEXT isbn "unique when set"
        INTEGER copies
    }
    SECTIONS {
        INTEGER id PK
        INTEGER parent_id FK "empty for the root"
        TEXT name
        INTEGER position
    }
    LOANS {
        TEXT id PK "L-1001"
        TEXT book_id FK
        TEXT member_id FK
        TEXT created_on
        TEXT borrowed_on
        TEXT due_date
        TEXT returned_on
        TEXT fine
        TEXT state "RESERVED BORROWED OVERDUE RETURNED CANCELLED"
        INTEGER renewals
    }
    HOLDS {
        TEXT id PK "H-1003"
        TEXT book_id FK
        TEXT member_id FK
        TEXT joined_on
        TEXT status "WAITING READY FULFILLED CANCELLED"
        TEXT ready_on
    }
    ROOMS {
        TEXT id PK "RM-1"
        TEXT name
        INTEGER capacity
        INTEGER staff_only "0 or 1"
    }
    ROOM_RESERVATIONS {
        TEXT id PK "R-1005"
        TEXT room_id FK
        TEXT member_id FK
        TEXT date
        INTEGER start_hour
        INTEGER end_hour
        TEXT purpose
    }
    ACCOUNTS {
        TEXT id PK "username"
        TEXT password_hash "PBKDF2"
        TEXT role "LIBRARIAN or MEMBER"
        TEXT member_id FK "member accounts only"
        TEXT created_on
    }
    SETTINGS {
        TEXT id PK "library, one row"
        INTEGER student_loan_days
        INTEGER student_max_loans
        TEXT student_fine_per_day
        INTEGER student_grace_days
        TEXT student_fine_cap
        INTEGER staff_loan_days
        INTEGER staff_max_loans
        TEXT staff_fine_per_day
        INTEGER staff_grace_days
        TEXT staff_fine_cap
        TEXT fine_limit
    }
```
