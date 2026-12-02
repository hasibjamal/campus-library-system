package edu.campus.library.infra.persistence.sqlite;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Reads database/schema.sql (packaged as /db/schema.sql) and splits it into single statements. */
public final class SchemaScript {
    static final String RESOURCE = "/db/schema.sql";

    private SchemaScript() {
    }

    /** The statements of the packaged schema file. */
    public static List<String> load() {
        try (InputStream in = SchemaScript.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new DataAccessException(RESOURCE + " is missing from the build", null);
            }
            return statements(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new DataAccessException("Cannot read " + RESOURCE, e);
        }
    }

    /** Drops "--" comments and blank lines, then splits on semicolons at the end of a line. */
    public static List<String> statements(String sql) {
        List<String> out = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String raw : sql.split("\\R")) {
            int comment = raw.indexOf("--");
            String line = (comment >= 0 ? raw.substring(0, comment) : raw).strip();
            if (line.isEmpty()) {
                continue;
            }
            if (current.length() > 0) {
                current.append(' ');
            }
            current.append(line);
            if (line.endsWith(";")) {
                out.add(current.substring(0, current.length() - 1).strip());
                current.setLength(0);
            }
        }
        if (!current.toString().isBlank()) {
            out.add(current.toString().strip());
        }
        return out;
    }
}
