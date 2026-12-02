package edu.campus.library;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Settings for starting the app, read from a {@code .env} file in the working folder and from real
 * environment variables. A real environment variable wins over the file, and a command-line option
 * (handled in App) wins over both. See .env.example for the keys.
 */
public final class Config {
    private final Map<String, String> values;

    Config(Map<String, String> fromFile, Map<String, String> environment) {
        Map<String, String> merged = new HashMap<>(fromFile);
        merged.putAll(environment);
        this.values = Map.copyOf(merged);
    }

    /** .env in the working folder (if there is one) plus the process environment. */
    public static Config load() {
        return new Config(readEnvFile(Path.of(".env")), System.getenv());
    }

    public Optional<String> get(String key) {
        String v = values.get(key);
        return v == null || v.isBlank() ? Optional.empty() : Optional.of(v);
    }

    public String get(String key, String fallback) {
        return get(key).orElse(fallback);
    }

    public int port(String key, int fallback) {
        String v = get(key, String.valueOf(fallback));
        try {
            int port = Integer.parseInt(v.trim());
            if (port < 0 || port > 65535) {
                throw new NumberFormatException();
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a port number between 0 and 65535, not " + v);
        }
    }

    static Map<String, String> readEnvFile(Path file) {
        if (!Files.isRegularFile(file)) {
            return Map.of();
        }
        try {
            return parse(Files.readString(file));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
    }

    /**
     * KEY=value lines. Blank lines and lines starting with # are skipped, "export " in front is
     * allowed, and a value in single or double quotes keeps its spaces and # signs.
     */
    static Map<String, String> parse(String text) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String raw : text.split("\\R")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("export ")) {
                line = line.substring("export ".length()).strip();
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = line.substring(0, eq).strip();
            String value = line.substring(eq + 1).strip();
            if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"")
                    || value.startsWith("'") && value.endsWith("'"))) {
                value = value.substring(1, value.length() - 1);
            } else {
                int hash = value.indexOf(" #");
                if (hash >= 0) {
                    value = value.substring(0, hash).strip();
                }
            }
            out.put(key, value);
        }
        return out;
    }
}
