package edu.campus.library.web;

import java.util.List;
import java.util.stream.Collectors;

/** Writes spreadsheet-friendly CSV (RFC 4180): commas, quotes and line breaks are quoted. */
final class Csv {
    private Csv() {
    }

    static String write(List<String> header, List<List<Object>> rows) {
        StringBuilder sb = new StringBuilder(line(List.copyOf(header)));
        for (List<Object> row : rows) {
            sb.append(line(row));
        }
        return sb.toString();
    }

    private static String line(List<?> cells) {
        return cells.stream().map(v -> cell(String.valueOf(v))).collect(Collectors.joining(",")) + "\r\n";
    }

    static String cell(String v) {
        boolean quote = v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r");
        return quote ? "\"" + v.replace("\"", "\"\"") + "\"" : v;
    }
}
