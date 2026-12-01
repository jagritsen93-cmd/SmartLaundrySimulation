package com.assignment.laundry.model;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe FIFO record of the customers currently waiting for a resource.
 *
 * The real blocking is done by the Semaphore of each service; this queue only makes the
 * waiting customers visible (queue length, who is waiting, how long). A lock-free
 * ConcurrentLinkedQueue is enough because customer threads only add/remove themselves
 * and the GUI only takes snapshots, so nobody needs to hold a lock while others wait.
 */
public class WaitQueue {

    public record Entry(int customerId, long enqueuedAtMs) {}

    private final String name;
    private final ConcurrentLinkedQueue<Entry> entries = new ConcurrentLinkedQueue<>();
    private final AtomicInteger size = new AtomicInteger();
    private final AtomicInteger peak = new AtomicInteger();

    public WaitQueue(String name) { this.name = name; }

    public int enter(int customerId, long now) {
        entries.add(new Entry(customerId, now));
        int n = size.incrementAndGet();
        peak.accumulateAndGet(n, Math::max);   // atomic "max so far", no lock needed
        return n;
    }

    /** Removes the customer if present. Safe to call twice. */
    public void leave(int customerId) {
        if (entries.removeIf(e -> e.customerId() == customerId)) size.decrementAndGet();
    }

    public int size()   { return size.get(); }
    public int peak()   { return peak.get(); }
    public String name() { return name; }

    public List<Entry> snapshot() { return new ArrayList<>(entries); }

    /** Longest time any currently waiting customer has been queued. */
    public long longestWaitMs(long now) {
        long max = 0;
        for (Entry e : entries) max = Math.max(max, now - e.enqueuedAtMs());
        return max;
    }
}
