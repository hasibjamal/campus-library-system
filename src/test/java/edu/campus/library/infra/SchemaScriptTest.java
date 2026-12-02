package edu.campus.library.infra;

import edu.campus.library.infra.persistence.sqlite.SchemaScript;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaScriptTest {

    private static Path schemaFile() {
        Path p = Path.of("database", "schema.sql");
        return Files.exists(p) ? p : Path.of("..", "database", "schema.sql");
    }

    @Test
    void schemaFileDefinesEveryTable() throws Exception {
        List<String> statements = SchemaScript.statements(Files.readString(schemaFile()));
        Set<String> tables = statements.stream()
                .map(s -> s.replaceAll("(?s)CREATE TABLE IF NOT EXISTS (\\w+).*", "$1"))
                .collect(Collectors.toSet());
        assertEquals(Set.of("members", "loans", "rooms", "room_reservations", "sections", "settings",
                "accounts", "holds", "books"), tables);
        assertTrue(statements.stream().allMatch(s -> s.startsWith("CREATE TABLE IF NOT EXISTS")));
        assertTrue(statements.stream().noneMatch(s -> s.contains("--")), "comments are removed");
    }

    @Test
    void splitsOnSemicolonsAndIgnoresComments() {
        List<String> s = SchemaScript.statements("-- a comment\nCREATE TABLE a (x TEXT); -- trailing\n\n"
                + "CREATE TABLE b (\n  y INTEGER -- note\n);\n");
        assertEquals(List.of("CREATE TABLE a (x TEXT)", "CREATE TABLE b ( y INTEGER )"), s);
    }
}
