package edu.campus.library;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigTest {
    @TempDir
    Path dir;

    @Test
    void readsKeyValueLines() {
        Map<String, String> m = Config.parse("""
                # a comment
                LIBRARY_PASSWORD=secret-pass
                export LIBRARY_PORT = 8080
                LIBRARY_STORE=file   # trailing note
                QUOTED="has # and spaces "
                SINGLE='x y'
                not a setting
                =no-key
                """);
        assertEquals("secret-pass", m.get("LIBRARY_PASSWORD"));
        assertEquals("8080", m.get("LIBRARY_PORT"));
        assertEquals("file", m.get("LIBRARY_STORE"));
        assertEquals("has # and spaces ", m.get("QUOTED"));
        assertEquals("x y", m.get("SINGLE"));
        assertEquals(5, m.size());
    }

    @Test
    void environmentWinsOverTheFile() throws Exception {
        Path env = dir.resolve(".env");
        Files.writeString(env, "LIBRARY_PORT=8080\nLIBRARY_STORE=file\n");
        Config c = new Config(Config.readEnvFile(env), Map.of("LIBRARY_PORT", "9090"));
        assertEquals(9090, c.port("LIBRARY_PORT", 7070));
        assertEquals("file", c.get("LIBRARY_STORE", "sqlite"));
        assertEquals("library123", c.get("LIBRARY_PASSWORD", "library123"));
        assertTrue(Config.readEnvFile(dir.resolve("missing.env")).isEmpty());
    }

    @Test
    void badPortIsExplained() {
        Config c = new Config(Map.of("LIBRARY_PORT", "seventy"), Map.of());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> c.port("LIBRARY_PORT", 7070));
        assertTrue(e.getMessage().contains("LIBRARY_PORT"));
        assertThrows(IllegalArgumentException.class, () -> new Config(Map.of("P", "70000"), Map.of()).port("P", 1));
    }

    @Test
    void exampleFileListsEveryKey() throws Exception {
        Path example = Files.exists(Path.of(".env.example")) ? Path.of(".env.example") : Path.of("..", ".env.example");
        if (!Files.exists(example)) {
            return;   // run from another folder
        }
        Map<String, String> m = Config.parse(Files.readString(example));
        assertEquals(java.util.Set.of("LIBRARY_PASSWORD", "LIBRARY_PORT", "LIBRARY_STORE", "LIBRARY_DATA_DIR"), m.keySet());
    }
}
