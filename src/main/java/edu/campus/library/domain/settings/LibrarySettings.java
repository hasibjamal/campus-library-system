package edu.campus.library.domain.settings;

import edu.campus.library.domain.Identifiable;
import edu.campus.library.domain.member.MemberType;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/** The library's lending rules, changeable by librarians. Stored once, under the id "library". */
public final class LibrarySettings implements Identifiable, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    public static final String ID = "library";

    private final TypeRules student;
    private final TypeRules staff;
    private final BigDecimal fineLimit;

    /** @param fineLimit unpaid fines above this amount stop a reader from borrowing */
    public LibrarySettings(TypeRules student, TypeRules staff, BigDecimal fineLimit) {
        this.student = Objects.requireNonNull(student);
        this.staff = Objects.requireNonNull(staff);
        this.fineLimit = TypeRules.money("Fine limit", fineLimit, "1000.00");
    }

    /** The rules the library started with (same as version 1.2). */
    public static LibrarySettings defaults() {
        return new LibrarySettings(
                new TypeRules(14, 3, new BigDecimal("0.50"), 0, new BigDecimal("20.00")),
                new TypeRules(28, 10, new BigDecimal("0.25"), 2, new BigDecimal("10.00")),
                new BigDecimal("5.00"));
    }

    @Override
    public String id() {
        return ID;
    }

    public TypeRules rulesFor(MemberType type) {
        return type == MemberType.STAFF ? staff : student;
    }

    public TypeRules student() {
        return student;
    }

    public TypeRules staff() {
        return staff;
    }

    public BigDecimal fineLimit() {
        return fineLimit;
    }
}
