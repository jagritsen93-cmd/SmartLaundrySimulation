package com.assignment.laundry.model;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Shared statistics updated by many customer threads at once.
 *
 * Every counter is an Atomic* so concurrent updates cannot be lost (a plain int++ is a
 * read-modify-write race). "Maximum so far" values use updateAndGet(Math::max), which is
 * an atomic compare-and-set loop - no synchronized block is needed.
 */
public class SimulationStats {

    private final ConcurrentLinkedQueue<CustomerStats> completed = new ConcurrentLinkedQueue<>();

    private final AtomicInteger totalArrived        = new AtomicInteger(0);
    private final AtomicInteger totalServed         = new AtomicInteger(0);
    private final AtomicInteger totalWasherFailures = new AtomicInteger(0);
    private final AtomicInteger totalPayFailures    = new AtomicInteger(0);

    private final AtomicInteger maxConcurrentWashers  = new AtomicInteger(0);
    private final AtomicInteger maxConcurrentDryers   = new AtomicInteger(0);
    private final AtomicInteger maxPaymentQueueLength = new AtomicInteger(0);
    private final AtomicInteger maxWashQueueLength    = new AtomicInteger(0);
    private final AtomicInteger maxDryQueueLength     = new AtomicInteger(0);

    private final AtomicInteger currentWashers = new AtomicInteger(0);
    private final AtomicInteger currentDryers  = new AtomicInteger(0);

    private final AtomicLong totalCompletionMs = new AtomicLong(0);
    private final AtomicLong totalWashWaitMs   = new AtomicLong(0);
    private final AtomicLong totalDryWaitMs    = new AtomicLong(0);
    private final AtomicLong totalPayWaitMs    = new AtomicLong(0);
    private final AtomicLong totalWashMs       = new AtomicLong(0);
    private final AtomicLong totalDryMs        = new AtomicLong(0);
    private final AtomicLong totalPayMs        = new AtomicLong(0);

    // ── Arrival ──────────────────────────────────────────────────────────
    public void customerArrived() { totalArrived.incrementAndGet(); }

    // ── Washer concurrency tracking ─────────────────────────────────────
    public void washerAcquired() {
        int n = currentWashers.incrementAndGet();
        maxConcurrentWashers.updateAndGet(m -> Math.max(m, n));
    }
    public void washerReleased() { currentWashers.decrementAndGet(); }

    // ── Dryer concurrency tracking ───────────────────────────────────────
    public void dryerAcquired() {
        int n = currentDryers.incrementAndGet();
        maxConcurrentDryers.updateAndGet(m -> Math.max(m, n));
    }
    public void dryerReleased() { currentDryers.decrementAndGet(); }

    // ── Queue peaks ──────────────────────────────────────────────────────
    public void updatePaymentQueueLength(int len) { maxPaymentQueueLength.updateAndGet(m -> Math.max(m, len)); }
    public void updateWashQueueLength(int len)    { maxWashQueueLength.updateAndGet(m -> Math.max(m, len)); }
    public void updateDryQueueLength(int len)     { maxDryQueueLength.updateAndGet(m -> Math.max(m, len)); }

    // ── Failure counters ─────────────────────────────────────────────────
    public void recordWasherFailure() { totalWasherFailures.incrementAndGet(); }
    public void recordPayFailure()    { totalPayFailures.incrementAndGet(); }

    // ── Customer completion ──────────────────────────────────────────────
    public void recordCompletion(CustomerStats cs) {
        completed.add(cs);
        totalServed.incrementAndGet();
        totalCompletionMs.addAndGet(cs.totalTimeMs());
        totalWashWaitMs.addAndGet(cs.washWaitMs);
        totalDryWaitMs .addAndGet(cs.dryWaitMs);
        totalPayWaitMs .addAndGet(cs.payWaitMs);
        totalWashMs    .addAndGet(cs.washDurationMs());
        totalDryMs     .addAndGet(cs.dryDurationMs());
        totalPayMs     .addAndGet(cs.payDurationMs());
    }

    // ── Snapshot getters ─────────────────────────────────────────────────
    public int  getTotalArrived()             { return totalArrived.get(); }
    public int  getTotalServed()              { return totalServed.get(); }
    public int  getTotalWasherFailures()      { return totalWasherFailures.get(); }
    public int  getTotalPayFailures()         { return totalPayFailures.get(); }
    public int  getMaxConcurrentWashers()     { return maxConcurrentWashers.get(); }
    public int  getMaxConcurrentDryers()      { return maxConcurrentDryers.get(); }
    public int  getMaxPaymentQueueLength()    { return maxPaymentQueueLength.get(); }
    public int  getMaxWashQueueLength()       { return maxWashQueueLength.get(); }
    public int  getMaxDryQueueLength()        { return maxDryQueueLength.get(); }
    public int  getCurrentWashers()           { return currentWashers.get(); }
    public int  getCurrentDryers()            { return currentDryers.get(); }

    public double avgCompletionMs() { return avg(totalCompletionMs); }
    public double avgWashWaitMs()   { return avg(totalWashWaitMs); }
    public double avgDryWaitMs()    { return avg(totalDryWaitMs); }
    public double avgPayWaitMs()    { return avg(totalPayWaitMs); }
    public double avgWashMs()       { return avg(totalWashMs); }
    public double avgDryMs()        { return avg(totalDryMs); }
    public double avgPayMs()        { return avg(totalPayMs); }

    private double avg(AtomicLong sum) {
        int c = totalServed.get();
        return c == 0 ? 0.0 : (double) sum.get() / c;
    }
}
