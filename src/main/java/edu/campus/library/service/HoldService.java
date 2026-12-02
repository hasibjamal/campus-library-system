package edu.campus.library.service;

import edu.campus.library.domain.Repository;
import edu.campus.library.domain.catalog.Book;
import edu.campus.library.domain.event.LoanEvent;
import edu.campus.library.domain.event.LoanListener;
import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.hold.HoldStatus;
import edu.campus.library.domain.member.Member;

import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Waitlist for books that are on loan. It is an Observer of loan events:
 * a return or cancelled reservation keeps the book for the next reader and
 * notifies them; a loan by that reader completes their hold.
 */
public class HoldService implements LoanListener {
    private static final Comparator<Hold> QUEUE_ORDER =
            Comparator.comparing(Hold::joinedOn).thenComparing(Hold::id);

    private final Repository<Hold> holds;
    private final LoanService loans;
    private final MemberService members;
    private final CatalogService catalog;
    private final List<NotificationChannel> channels;
    private final SimulatedDate date;
    private final IdGenerator ids;

    public HoldService(Repository<Hold> holds, LoanService loans, MemberService members, CatalogService catalog,
                       List<NotificationChannel> channels, SimulatedDate date, IdGenerator ids) {
        this.holds = holds;
        this.loans = loans;
        this.members = members;
        this.catalog = catalog;
        this.channels = List.copyOf(channels);
        this.date = date;
        this.ids = ids;
    }

    /** Puts a reader at the end of the queue for a book that is not free right now. */
    public Hold join(String memberId, String bookId) {
        Member member = members.get(memberId);
        Book book = catalog.getBook(bookId);
        long kept = openHoldsFor(bookId).stream().filter(h -> h.status() == HoldStatus.READY).count();
        if (loans.copiesFree(bookId) > kept) {
            throw new IllegalStateException("Book " + bookId + " is available — lend it directly");
        }
        if (loans.activeLoansOf(memberId).stream().anyMatch(l -> l.bookId().equals(bookId))) {
            throw new IllegalStateException(member.name() + " already has " + book.title());
        }
        if (openHoldsFor(bookId).stream().anyMatch(h -> h.memberId().equals(memberId))) {
            throw new IllegalStateException(member.name() + " is already on the waitlist for " + book.title());
        }
        return holds.save(new Hold(ids.next("H"), bookId, memberId, date.today()));
    }

    public Hold cancel(String holdId) {
        Hold hold = get(holdId);
        boolean wasReady = hold.status() == HoldStatus.READY;
        hold.cancel();
        holds.save(hold);
        if (wasReady) {
            keepFreeCopies(hold.bookId());
        }
        return hold;
    }

    public Hold get(String holdId) {
        return holds.findById(holdId).orElseThrow(() -> new NoSuchElementException("No hold " + holdId));
    }

    /** WAITING and READY holds for a book, in queue order. */
    public List<Hold> openHoldsFor(String bookId) {
        return holds.findAll().stream()
                .filter(h -> h.bookId().equals(bookId) && h.status().isOpen())
                .sorted(QUEUE_ORDER)
                .toList();
    }

    public List<Hold> holdsOf(String memberId) {
        return holds.findAll().stream().filter(h -> h.memberId().equals(memberId)).sorted(QUEUE_ORDER).toList();
    }

    public List<Hold> all() {
        return holds.findAll().stream().sorted(QUEUE_ORDER).toList();
    }

    /** 1 for the first waiting reader; 0 when the book is already kept for this reader. */
    public int position(Hold hold) {
        if (hold.status() == HoldStatus.READY) {
            return 0;
        }
        List<Hold> waiting = openHoldsFor(hold.bookId()).stream().filter(h -> h.status() == HoldStatus.WAITING).toList();
        return waiting.indexOf(hold) + 1;
    }

    @Override
    public void onLoanEvent(LoanEvent e) {
        switch (e.type()) {
            case RETURNED, CANCELLED -> keepFreeCopies(e.bookId());
            case RESERVED, BORROWED -> openHoldsFor(e.bookId()).stream()
                    .filter(h -> h.memberId().equals(e.memberId()))
                    .findFirst()
                    .ifPresent(h -> {
                        h.fulfil();
                        holds.save(h);
                    });
            default -> {
                // other events do not change the waitlist
            }
        }
    }

    /** Keeps one free copy for each waiting reader, in queue order, until no free copy is left. */
    private void keepFreeCopies(String bookId) {
        while (true) {
            long kept = openHoldsFor(bookId).stream().filter(h -> h.status() == HoldStatus.READY).count();
            boolean someoneWaiting = openHoldsFor(bookId).stream().anyMatch(h -> h.status() == HoldStatus.WAITING);
            if (!someoneWaiting || loans.copiesFree(bookId) <= kept) {
                return;
            }
            promoteNext(bookId);
        }
    }

    private void promoteNext(String bookId) {
        Optional<Hold> next = openHoldsFor(bookId).stream().filter(h -> h.status() == HoldStatus.WAITING).findFirst();
        next.ifPresent(h -> {
            h.markReady(date.today());
            holds.save(h);
            Member m = members.get(h.memberId());
            String title = catalog.findBook(bookId).map(Book::title).orElse(bookId);
            channels.forEach(c -> c.send(m, "Your book is ready",
                    "\"" + title + "\" is back and kept for you at the desk."));
        });
    }
}
