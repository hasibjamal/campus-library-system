package edu.campus.library.service;

import edu.campus.library.domain.catalog.Book;
import edu.campus.library.domain.catalog.CatalogRepository;
import edu.campus.library.domain.catalog.CatalogVisitor;
import edu.campus.library.domain.catalog.Section;

import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;

public class CatalogService {
    static final int MAX_DESCRIPTION = 1000;
    static final int MAX_COVER_URL = 500;

    private final CatalogRepository repository;
    private final IdGenerator ids;

    public CatalogService(CatalogRepository repository, IdGenerator ids) {
        this.repository = repository;
        this.ids = ids;
    }

    public Section root() {
        return repository.loadRoot();
    }

    public Optional<Book> findBook(String bookId) {
        return root().findBook(bookId);
    }

    public Book getBook(String bookId) {
        return findBook(bookId).orElseThrow(() -> new NoSuchElementException("No book " + bookId));
    }

    public List<Book> search(String text) {
        String q = text.toLowerCase(Locale.ROOT);
        return root().books()
                .filter(b -> b.title().toLowerCase(Locale.ROOT).contains(q)
                        || b.author().toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    /**
     * Adds a book under a section path such as "Science/Computing".
     * Missing sections are created.
     */
    public Book addBook(String sectionPath, String title, String author, int year) {
        Section root = root();
        Section target = root;
        for (String part : sectionPath.split("/")) {
            if (part.isBlank()) {
                continue;
            }
            Section current = target;
            target = current.subSection(part).orElseGet(() -> {
                Section created = new Section(part.trim());
                current.add(created);
                return created;
            });
        }
        Book book = new Book(ids.next("B"), required(title, "Title"), required(author, "Author"), year);
        target.add(book);
        repository.saveRoot(root);
        return book;
    }

    public Book updateBook(String bookId, String title, String author, int year) {
        Book current = getBook(bookId);
        Book updated = current.withBasics(required(title, "Title"), required(author, "Author"), year);
        Section root = root();
        root.replaceBook(updated);
        repository.saveRoot(root);
        return updated;
    }

    /** Sets the blurb and cover picture of a book. Blank values clear them. */
    public Book setDetails(String bookId, String description, String coverUrl) {
        Book updated = getBook(bookId).withDetails(cleanDescription(description), cleanCover(coverUrl));
        Section root = root();
        root.replaceBook(updated);
        repository.saveRoot(root);
        return updated;
    }

    /** Adds a book together with its blurb and cover; both are checked before anything is saved. */
    public Book addBook(String sectionPath, String title, String author, int year, String description, String coverUrl) {
        String text = cleanDescription(description);
        String cover = cleanCover(coverUrl);
        Book added = addBook(sectionPath, title, author, year);
        return text.isEmpty() && cover.isEmpty() ? added : setDetails(added.id(), text, cover);
    }

    public static final int MAX_COPIES = 99;

    /**
     * Sets the ISBN and the number of copies. The ISBN may be typed with dashes or spaces; it is
     * stored as digits (plus a final X for ISBN-10) and must have a valid check digit and be unique.
     */
    public Book setStock(String bookId, String isbn, int copies) {
        Book current = getBook(bookId);
        String clean = cleanIsbn(isbn);
        if (!clean.isEmpty()) {
            root().books().filter(b -> clean.equals(b.isbn()) && !b.id().equals(bookId)).findFirst().ifPresent(b -> {
                throw new IllegalStateException("ISBN " + clean + " already belongs to " + b.id() + " \"" + b.title()
                        + "\"; add copies to that book instead");
            });
        }
        checkCopies(copies);
        Book updated = current.withStock(clean, copies);
        Section root = root();
        root.replaceBook(updated);
        repository.saveRoot(root);
        return updated;
    }

    public Optional<Book> findByIsbn(String isbn) {
        String clean = cleanIsbn(isbn);
        return clean.isEmpty() ? Optional.empty() : root().books().filter(b -> clean.equals(b.isbn())).findFirst();
    }

    public static void checkCopies(int copies) {
        if (copies < 1 || copies > MAX_COPIES) {
            throw new IllegalArgumentException("Copies must be between 1 and " + MAX_COPIES);
        }
    }

    /** Removes dashes and spaces and checks the ISBN-10 or ISBN-13 check digit. Empty stays empty. */
    public static String cleanIsbn(String isbn) {
        String s = isbn == null ? "" : isbn.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        if (s.isEmpty()) {
            return s;
        }
        if (s.matches("\\d{9}[\\dX]")) {
            int sum = 0;
            for (int i = 0; i < 10; i++) {
                int d = s.charAt(i) == 'X' ? 10 : s.charAt(i) - '0';
                sum += d * (10 - i);
            }
            if (sum % 11 == 0) {
                return s;
            }
        } else if (s.matches("\\d{13}")) {
            int sum = 0;
            for (int i = 0; i < 13; i++) {
                sum += (s.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
            }
            if (sum % 10 == 0) {
                return s;
            }
        }
        throw new IllegalArgumentException("ISBN " + isbn + " is not a valid ISBN-10 or ISBN-13");
    }

    private static String cleanDescription(String description) {
        String text = description == null ? "" : description.strip();
        if (text.length() > MAX_DESCRIPTION) {
            throw new IllegalArgumentException("Description is longer than " + MAX_DESCRIPTION + " characters");
        }
        return text;
    }

    private static String cleanCover(String coverUrl) {
        String cover = coverUrl == null ? "" : coverUrl.strip();
        if (!cover.isEmpty() && !(cover.startsWith("https://") || cover.startsWith("http://"))) {
            throw new IllegalArgumentException("Cover must be a web address starting with http:// or https://");
        }
        if (cover.length() > MAX_COVER_URL) {
            throw new IllegalArgumentException("Cover address is longer than " + MAX_COVER_URL + " characters");
        }
        return cover;
    }

    public void deleteBook(String bookId) {
        Section root = root();
        if (!root.removeBook(bookId)) {
            throw new NoSuchElementException("No book " + bookId);
        }
        repository.saveRoot(root);
    }

    private static final int MAX_TEXT = 200;

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        if (value.trim().length() > MAX_TEXT) {
            throw new IllegalArgumentException(field + " is longer than " + MAX_TEXT + " characters");
        }
        return value.trim();
    }

    public <R> R report(CatalogVisitor<R> visitor) {
        return root().accept(visitor);
    }
}
