-- Campus Library System: database schema (SQLite)
--
-- This is the one place the tables are defined. The website runs this file on every start
-- (CREATE TABLE IF NOT EXISTS), so a new database file is created automatically in data/library.db.
-- Columns added in later versions are added to older files by SqliteDatabase (ALTER TABLE).
--
-- Conventions
--   * ids are text such as M-1, B-3, L-1001 (prefix + number)
--   * dates are text in ISO format yyyy-MM-dd; money is text with two decimals, e.g. '2.50'
--   * booleans are INTEGER 0/1
--   * relations are checked by the program (see docs/database/ER-diagram.md), not by FOREIGN KEY
--     constraints, so a loan's history stays when a book or member is later removed

-- Library members (students and staff)
CREATE TABLE IF NOT EXISTS members (
    id            TEXT PRIMARY KEY,           -- M-1
    name          TEXT NOT NULL,
    email         TEXT NOT NULL,
    type          TEXT NOT NULL,              -- STUDENT | STAFF
    active        INTEGER NOT NULL,           -- 1 active, 0 deactivated
    fine_balance  TEXT NOT NULL               -- unpaid fines, e.g. '1.50'
);

-- Loans and reservations of a book by a member (State pattern: state column)
CREATE TABLE IF NOT EXISTS loans (
    id           TEXT PRIMARY KEY,            -- L-1001
    book_id      TEXT NOT NULL,               -- books.id
    member_id    TEXT NOT NULL,               -- members.id
    created_on   TEXT NOT NULL,
    borrowed_on  TEXT,                        -- empty while only reserved
    due_date     TEXT,
    returned_on  TEXT,
    fine         TEXT NOT NULL,               -- fine charged at return
    state        TEXT NOT NULL,               -- RESERVED | BORROWED | OVERDUE | RETURNED | CANCELLED
    renewals     INTEGER NOT NULL
);

-- Study rooms
CREATE TABLE IF NOT EXISTS rooms (
    id          TEXT PRIMARY KEY,             -- RM-1
    name        TEXT NOT NULL,
    capacity    INTEGER NOT NULL,
    staff_only  INTEGER NOT NULL              -- 1 = only staff may book it
);

-- Bookings of a study room by a member, in whole hours
CREATE TABLE IF NOT EXISTS room_reservations (
    id          TEXT PRIMARY KEY,             -- R-1005
    room_id     TEXT NOT NULL,                -- rooms.id
    member_id   TEXT NOT NULL,                -- members.id
    date        TEXT NOT NULL,
    start_hour  INTEGER NOT NULL,             -- 8..21
    end_hour    INTEGER NOT NULL,             -- at most 3 hours after start_hour
    purpose     TEXT NOT NULL
);

-- Catalogue tree (Composite pattern): sections inside sections
CREATE TABLE IF NOT EXISTS sections (
    id         INTEGER PRIMARY KEY,
    parent_id  INTEGER,                       -- sections.id, empty for the root "Catalogue"
    name       TEXT NOT NULL,
    position   INTEGER NOT NULL               -- order among its parent's children
);

-- Lending rules that librarians can change on the Settings page (one row, id 'library')
CREATE TABLE IF NOT EXISTS settings (
    id                    TEXT PRIMARY KEY,
    student_loan_days     INTEGER NOT NULL,
    student_max_loans     INTEGER NOT NULL,
    student_fine_per_day  TEXT NOT NULL,
    student_grace_days    INTEGER NOT NULL,
    student_fine_cap      TEXT NOT NULL,
    staff_loan_days       INTEGER NOT NULL,
    staff_max_loans       INTEGER NOT NULL,
    staff_fine_per_day    TEXT NOT NULL,
    staff_grace_days      INTEGER NOT NULL,
    staff_fine_cap        TEXT NOT NULL,
    fine_limit            TEXT NOT NULL       -- unpaid fines above this stop borrowing
);

-- Website logins (librarians and members)
CREATE TABLE IF NOT EXISTS accounts (
    id             TEXT PRIMARY KEY,          -- username, lower case
    password_hash  TEXT NOT NULL,             -- PBKDF2, never the password itself
    role           TEXT NOT NULL,             -- LIBRARIAN | MEMBER
    member_id      TEXT,                      -- members.id for MEMBER accounts
    created_on     TEXT NOT NULL
);

-- Waitlist entries for books that are out
CREATE TABLE IF NOT EXISTS holds (
    id         TEXT PRIMARY KEY,              -- H-1003
    book_id    TEXT NOT NULL,                 -- books.id
    member_id  TEXT NOT NULL,                 -- members.id
    joined_on  TEXT NOT NULL,
    status     TEXT NOT NULL,                 -- WAITING | READY | FULFILLED | CANCELLED
    ready_on   TEXT
);

-- Books (leaves of the catalogue tree)
CREATE TABLE IF NOT EXISTS books (
    id           TEXT PRIMARY KEY,            -- B-1
    section_id   INTEGER NOT NULL,            -- sections.id
    title        TEXT NOT NULL,
    author       TEXT NOT NULL,
    year         INTEGER NOT NULL,
    position     INTEGER NOT NULL,
    description  TEXT NOT NULL DEFAULT '',
    cover_url    TEXT NOT NULL DEFAULT '',
    isbn         TEXT NOT NULL DEFAULT '',    -- digits only, unique when not empty
    copies       INTEGER NOT NULL DEFAULT 1
);
