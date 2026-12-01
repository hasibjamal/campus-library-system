package edu.campus.library.web;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvTest {

    @Test
    void plainValuesAreNotQuoted() {
        assertEquals("B-1", Csv.cell("B-1"));
        assertEquals("1994", Csv.cell("1994"));
    }

    @Test
    void commasQuotesAndLineBreaksAreQuoted() {
        assertEquals("\"Gamma, Helm\"", Csv.cell("Gamma, Helm"));
        assertEquals("\"The \"\"Best\"\" Book\"", Csv.cell("The \"Best\" Book"));
        assertEquals("\"two\nlines\"", Csv.cell("two\nlines"));
    }

    @Test
    void writesHeaderAndRowsWithWindowsLineEndings() {
        String csv = Csv.write(List.of("id", "title"), List.of(List.of("B-1", "A, B"), List.of("B-2", 7)));
        assertEquals("id,title\r\nB-1,\"A, B\"\r\nB-2,7\r\n", csv);
    }
}
