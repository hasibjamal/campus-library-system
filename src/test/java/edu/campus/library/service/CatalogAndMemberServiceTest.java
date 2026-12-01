package edu.campus.library.service;

import edu.campus.library.domain.catalog.AuthorIndexReport;
import edu.campus.library.domain.catalog.Book;
import edu.campus.library.domain.member.Member;
import edu.campus.library.domain.member.MemberType;
import edu.campus.library.infra.persistence.InMemoryRepositoryFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogAndMemberServiceTest {
    private LibraryWorld w;

    @BeforeEach
    void setUp() {
        w = new LibraryWorld(new InMemoryRepositoryFactory());
    }

    @Test
    void addBookCreatesMissingSections() {
        Book b = w.catalog.addBook("Science/Computing", "Refactoring", "Fowler", 1999);
        assertTrue(b.id().startsWith("B-"));
        assertEquals("Refactoring",
                w.catalog.root().subSection("Science").orElseThrow()
                        .subSection("Computing").orElseThrow().findBook(b.id()).orElseThrow().title());
        w.catalog.addBook("Science", "Cosmos", "Sagan", 1980);
        assertEquals(1, w.catalog.root().children().stream()
                .filter(c -> c.name().equals("Science")).count(), "existing section reused");
    }

    @Test
    void overlongTextIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> w.catalog.addBook("Art", "t".repeat(201), "A", 2000));
        assertThrows(IllegalArgumentException.class, () -> w.catalog.updateBook("B-1", "Title", "a".repeat(201), 2000));
        assertEquals(200, w.catalog.addBook("Art", "t".repeat(200), "A", 2000).title().length());
    }

    @Test
    void searchMatchesTitleOrAuthorIgnoringCase() {
        assertEquals(1, w.catalog.search("book 3").size());
        assertEquals(1, w.catalog.search("AUTHOR 5").size());
        assertEquals(5, w.catalog.search("book").size());
        assertThrows(NoSuchElementException.class, () -> w.catalog.getBook("nope"));
    }

    @Test
    void reportsRunAnyVisitor() {
        Map<String, ?> index = w.catalog.report(new AuthorIndexReport());
        assertEquals(5, index.size());
    }

    @Test
    void registerAndPayFine() {
        Member m = w.members.register("New Reader", "new@campus.edu", MemberType.STUDENT);
        assertEquals(m.id(), w.members.get(m.id()).id());
        m.addFine(new BigDecimal("4.00"));
        w.members.save(m);
        assertEquals(new BigDecimal("4.00"), w.members.payFine(m.id(), new BigDecimal("4")));
        assertEquals(3, w.members.all().size());
        assertThrows(NoSuchElementException.class, () -> w.members.get("M-404"));
    }

    @Test
    void finePolicyNeedsAStrategyForEveryType() {
        assertThrows(IllegalArgumentException.class, () -> new FinePolicy(Map.of()));
    }

    @Test
    void simulatedDateOnlyMovesForward() {
        SimulatedDate d = new SimulatedDate(java.time.LocalDate.of(2026, 1, 1));
        d.advanceDays(3);
        assertEquals(java.time.LocalDate.of(2026, 1, 4), d.today());
        assertThrows(IllegalArgumentException.class, () -> d.advanceDays(-1));
    }

    @Test
    void bookDetailsCanBeSetAndSurviveEdits() {
        Book b = w.catalog.setDetails("B-1", "  The Gang of Four classic.  ", "https://example.org/gof.png");
        assertEquals("The Gang of Four classic.", b.description());
        Book edited = w.catalog.updateBook("B-1", "Design Patterns (2nd)", b.author(), b.year());
        assertEquals("https://example.org/gof.png", edited.coverUrl(), "editing the title keeps the cover");
        assertEquals("", w.catalog.setDetails("B-1", "", " ").coverUrl());
        assertThrows(IllegalArgumentException.class, () -> w.catalog.setDetails("B-1", "x", "javascript:alert(1)"));
        assertThrows(IllegalArgumentException.class, () -> w.catalog.setDetails("B-1", "x".repeat(1001), ""));
        assertThrows(java.util.NoSuchElementException.class, () -> w.catalog.setDetails("B-404", "", ""));
    }
}
