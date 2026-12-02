package edu.campus.library.infra.persistence.sqlite;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** One SQLite database file. Creates the tables on first use. */
public final class SqliteDatabase {
    private static final String[] SCHEMA = {
        "CREATE TABLE IF NOT EXISTS members (id TEXT PRIMARY KEY, name TEXT NOT NULL, email TEXT NOT NULL,"
            + " type TEXT NOT NULL, active INTEGER NOT NULL, fine_balance TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS loans (id TEXT PRIMARY KEY, book_id TEXT NOT NULL, member_id TEXT NOT NULL,"
            + " created_on TEXT NOT NULL, borrowed_on TEXT, due_date TEXT, returned_on TEXT, fine TEXT NOT NULL,"
            + " state TEXT NOT NULL, renewals INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS rooms (id TEXT PRIMARY KEY, name TEXT NOT NULL, capacity INTEGER NOT NULL,"
            + " staff_only INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS room_reservations (id TEXT PRIMARY KEY, room_id TEXT NOT NULL,"
            + " member_id TEXT NOT NULL, date TEXT NOT NULL, start_hour INTEGER NOT NULL,"
            + " end_hour INTEGER NOT NULL, purpose TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS sections (id INTEGER PRIMARY KEY, parent_id INTEGER, name TEXT NOT NULL,"
            + " position INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS settings (id TEXT PRIMARY KEY,"
            + " student_loan_days INTEGER NOT NULL, student_max_loans INTEGER NOT NULL, student_fine_per_day TEXT NOT NULL,"
            + " student_grace_days INTEGER NOT NULL, student_fine_cap TEXT NOT NULL,"
            + " staff_loan_days INTEGER NOT NULL, staff_max_loans INTEGER NOT NULL, staff_fine_per_day TEXT NOT NULL,"
            + " staff_grace_days INTEGER NOT NULL, staff_fine_cap TEXT NOT NULL, fine_limit TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS accounts (id TEXT PRIMARY KEY, password_hash TEXT NOT NULL, role TEXT NOT NULL,"
            + " member_id TEXT, created_on TEXT NOT NULL)",
        "CREATE TABLE IF NOT EXISTS holds (id TEXT PRIMARY KEY, book_id TEXT NOT NULL, member_id TEXT NOT NULL,"
            + " joined_on TEXT NOT NULL, status TEXT NOT NULL, ready_on TEXT)",
        "CREATE TABLE IF NOT EXISTS books (id TEXT PRIMARY KEY, section_id INTEGER NOT NULL, title TEXT NOT NULL,"
            + " author TEXT NOT NULL, year INTEGER NOT NULL, position INTEGER NOT NULL,"
            + " description TEXT NOT NULL DEFAULT '', cover_url TEXT NOT NULL DEFAULT '',"
            + " isbn TEXT NOT NULL DEFAULT '', copies INTEGER NOT NULL DEFAULT 1)"
    };

    /** Columns added after version 1.1. Older database files get them on first start. */
    private static final String[][] ADDED_COLUMNS = {
        {"books", "description", "TEXT NOT NULL DEFAULT ''"},
        {"books", "cover_url", "TEXT NOT NULL DEFAULT ''"},
        {"books", "isbn", "TEXT NOT NULL DEFAULT ''"},
        {"books", "copies", "INTEGER NOT NULL DEFAULT 1"},
    };

    private final String url;

    public SqliteDatabase(Path file) {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (java.io.IOException e) {
            throw new DataAccessException("Cannot create folder for " + file, e);
        }
        this.url = "jdbc:sqlite:" + file.toAbsolutePath();
        try (Connection c = connect(); Statement st = c.createStatement()) {
            for (String sql : SCHEMA) {
                st.execute(sql);
            }
            for (String[] col : ADDED_COLUMNS) {
                if (!hasColumn(c, col[0], col[1])) {
                    st.execute("ALTER TABLE " + col[0] + " ADD COLUMN " + col[1] + " " + col[2]);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Cannot create schema in " + file, e);
        }
    }

    private static boolean hasColumn(Connection c, String table, String column) throws SQLException {
        try (Statement st = c.createStatement();
             java.sql.ResultSet rs = st.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) {
                    return true;
                }
            }
            return false;
        }
    }

    public Connection connect() throws SQLException {
        return DriverManager.getConnection(url);
    }
}
