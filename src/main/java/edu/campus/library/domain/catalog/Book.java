package edu.campus.library.domain.catalog;

import edu.campus.library.domain.Identifiable;

import java.util.Objects;
import java.util.stream.Stream;

/** Leaf of the catalogue composite. One physical copy per Book in this version. */
public final class Book implements CatalogComponent, Identifiable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String title;
    private final String author;
    private final int year;
    private final String description;   // may be null in files written by version 1.1
    private final String coverUrl;

    public Book(String id, String title, String author, int year) {
        this(id, title, author, year, "", "");
    }

    public Book(String id, String title, String author, int year, String description, String coverUrl) {
        this.id = Objects.requireNonNull(id);
        this.title = Objects.requireNonNull(title);
        this.author = Objects.requireNonNull(author);
        this.year = year;
        this.description = description == null ? "" : description;
        this.coverUrl = coverUrl == null ? "" : coverUrl;
    }

    /** A copy with a new blurb and cover picture; title, author and year stay the same. */
    public Book withDetails(String newDescription, String newCoverUrl) {
        return new Book(id, title, author, year, newDescription, newCoverUrl);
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
