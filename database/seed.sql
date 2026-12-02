-- Campus Library System: demo data (SQLite)
--
-- The same data the website creates by itself on its first start (DemoData.java), as SQL, for
-- anyone who wants to fill a database by hand or look at it in a database tool:
--
--   sqlite3 data/library.db < database/schema.sql
--   sqlite3 data/library.db < database/seed.sql
--
-- No accounts are included: on start the website creates the librarian account from
-- LIBRARY_PASSWORD (default library123). Members create their own accounts on the sign-in page.

INSERT INTO members (id, name, email, type, active, fine_balance) VALUES
    ('M-1', 'Aigerim Sadykova',  'aigerim@campus.edu', 'STUDENT', 1, '0.00'),
    ('M-2', 'Daniyar Omarov',    'daniyar@campus.edu', 'STUDENT', 1, '0.00'),
    ('M-3', 'Dr. Elena Petrova', 'petrova@campus.edu', 'STAFF',   1, '0.00');

INSERT INTO rooms (id, name, capacity, staff_only) VALUES
    ('RM-1', 'Study Room A',         4,  0),
    ('RM-2', 'Group Room B',         8,  0),
    ('RM-3', 'Faculty Seminar Room', 20, 1);

-- Catalogue > Science > Computing / Mathematics, Catalogue > Humanities
INSERT INTO sections (id, parent_id, name, position) VALUES
    (1, NULL, 'Catalogue',   0),
    (2, 1,    'Science',     0),
    (3, 2,    'Computing',   0),
    (4, 2,    'Mathematics', 1),
    (5, 1,    'Humanities',  1);

INSERT INTO books (id, section_id, title, author, year, position, description, cover_url, isbn, copies) VALUES
    ('B-1', 3, 'Design Patterns',             'Gamma, Helm, Johnson, Vlissides', 1994, 0, '', '', '', 1),
    ('B-2', 3, 'Clean Architecture',          'Robert C. Martin',                2017, 1, '', '', '', 1),
    ('B-3', 3, 'Head First Design Patterns',  'Freeman, Robson',                 2020, 2, '', '', '', 1),
    ('B-4', 4, 'Linear Algebra Done Right',   'Sheldon Axler',                   2015, 0, '', '', '', 1),
    ('B-5', 5, 'Sapiens',                     'Yuval Noah Harari',               2011, 0, '', '', '', 1),
    ('B-6', 5, 'The Art of Thinking Clearly', 'Rolf Dobelli',                    2013, 1, '', '', '', 1);

-- The default lending rules (the same as LibrarySettings.defaults())
INSERT INTO settings (id,
    student_loan_days, student_max_loans, student_fine_per_day, student_grace_days, student_fine_cap,
    staff_loan_days, staff_max_loans, staff_fine_per_day, staff_grace_days, staff_fine_cap, fine_limit) VALUES
    ('library', 14, 3, '0.50', 0, '20.00', 28, 10, '0.25', 2, '10.00', '5.00');
