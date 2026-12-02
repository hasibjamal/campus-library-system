package edu.campus.library.infra.persistence.sqlite;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** One SQLite database file. Creates the tables on first use. */
public final class SqliteDatabase {
    // The tables are defined in database/schema.sql (packaged as /db/schema.sql), see SchemaScript.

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
            for (String sql : SchemaScript.load()) {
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
