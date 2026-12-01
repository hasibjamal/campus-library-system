package edu.campus.library.service;

import java.util.concurrent.atomic.AtomicLong;

/** Readable sequential ids such as L-1001. Seeded above existing ids on start. */
public class IdGenerator {
    private final AtomicLong next;

    public IdGenerator(long start) {
        this.next = new AtomicLong(start);
    }

    /** Makes sure the next id is at least {@code number}, e.g. after data was restored from a backup. */
    public void atLeast(long number) {
        next.accumulateAndGet(number, Math::max);
    }

    public String next(String prefix) {
        return prefix + "-" + next.getAndIncrement();
    }
}
