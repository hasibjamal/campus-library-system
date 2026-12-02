package edu.campus.library.service.eligibility;

import edu.campus.library.domain.catalog.Book;
import edu.campus.library.domain.member.Member;

/**
 * Everything the eligibility checks need, collected once by LoanService.
 *
 * @param copiesFree    copies of the book on the shelf right now
 * @param memberHasCopy the member already has a copy of this book (borrowed or reserved)
 */
public record LoanRequest(Member member, Book book, int activeLoans, int copiesFree, boolean memberHasCopy) {

    /** Single-copy shortcut used by older callers and tests. */
    public LoanRequest(Member member, Book book, int activeLoans, boolean bookAvailable) {
        this(member, book, activeLoans, bookAvailable ? 1 : 0, false);
    }

    public boolean bookAvailable() {
        return copiesFree > 0;
    }
}
