package edu.campus.library.domain.catalog;

import edu.campus.library.domain.Identifiable;

import java.util.Objects;
import java.util.stream.Stream;

/** Leaf of the catalogue composite: one title, with one or more physical copies. */
public final class Book implements CatalogComponent, Identifiable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String title;
    private final String author;
    private final int year;
    private final String description;   // may be null in files written by version 1.1
    private final String coverUrl;
    private final String isbn;          // may be null in files written before version 1.3
    private final int copies;           // 0 in files written before version 1.3, read as 1

    public Book(String id, String title, String author, int year) {
        this(id, title, author, year, "", "");
    }

    public Book(String id, String title, String author, int year, String description, String coverUrl) {
        this(id, title, author, year, description, coverUrl, "", 1);
    }

    public Book(String id, String title, String author, int year, String description, String coverUrl,
                String isbn, int copies) {
        this.id = Objects.requireNonNull(id);
        this.title = Objects.requireNonNull(title);
        this.author = Objects.requireNonNull(author);
        this.year = year;
        this.description = description == null ? "" : description;
        this.coverUrl = coverUrl == null ? "" : coverUrl;
        this.isbn = isbn == null ? "" : isbn;
        if (copies < 1) {
            throw new IllegalArgumentException("A book needs at least one copy");
        }
        this.copies = copies;
    }

    /** A copy with a new blurb and cover picture; everything else stays the same. */
    public Book withDetails(String newDescription, String newCoverUrl) {
        return new Book(id, title, author, year, newDescription, newCoverUrl, isbn(), copies());
    }

    /** A copy with a new ISBN and number of physical copies; everything else stays the same. */
    public Book withStock(String newIsbn, int newCopies) {
        return new Book(id, title, author, year, description(), coverUrl(), newIsbn, newCopies);
    }

    /** A copy with new title, author and year; blurb, cover, ISBN and copies stay the same. */
    public Book withBasics(String newTitle, String newAuthor, int newYear) {
        return new Book(id, newTitle, newAuthor, newYear, description(), coverUrl(), isbn(), copies());
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String name() {
        return title;
    }

    public String title() {
        return title;
    }

    public String author() {
        return author;
    }

    public int year() {
        return year;
    }

    /** Short blurb shown on the book page; empty when nobody wrote one. */
    public String description() {
        return description == null ? "" : description;
    }

    /** ISBN-10 or ISBN-13 digits without dashes; empty when not known. */
    public String isbn() {
        return isbn == null ? "" : isbn;
    }

    /** How many physical copies the library owns (at least 1). */
    public int copies() {
        return copies < 1 ? 1 : copies;
    }

    /** Web address of a cover picture (http or https); empty means the generated cover is used. */
    public String coverUrl() {
        return coverUrl == null ? "" : coverUrl;
    }

    @Override
    public Stream<Book> books() {
        return Stream.of(this);
    }

    @Override
    public <R> R accept(CatalogVisitor<R> visitor) {
        return visitor.visitBook(this);
    }

    @Override
    public String toString() {
        return id + " \"" + title + "\" by " + author + " (" + year + ")";
    }
}
