package com.assignment.laundry.util;

import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The single time source of one simulation run.
 *
 * Why it exists: the original code used System.currentTimeMillis() and Thread.sleep(), so the
 * Pause button could not stop anything - the flag was never read and wall-clock time kept
 * running. Every thread now sleeps through {@link #sleep(long)}, which
 *   1. blocks on a Condition while the simulation is paused (no busy waiting), and
 *   2. measures time on a clock that does NOT advance during a pause,
 * so a pause freezes every wash/dry/payment cycle exactly where it is and resume continues it.
 * The optional speed factor lets a long run be demonstrated faster.
 */
public final class SimClock {

    private final double speed;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition resumed = lock.newCondition();

    private boolean started;
    private volatile boolean paused;
    private long startNanos;
    private long pausedTotalNanos;
    private long pauseStartNanos;
    private long frozenAtMs = -1;

    public SimClock(double speed) { this.speed = speed <= 0 ? 1.0 : speed; }

    public double speed() { return speed; }

    public void start() {
        lock.lock();
        try { startNanos = System.nanoTime(); started = true; }
        finally { lock.unlock(); }
    }

    /** Simulation milliseconds since start, excluding paused time. 0 before start. */
    public long now() {
        lock.lock();
        try {
            if (!started) return 0;
            if (frozenAtMs >= 0) return frozenAtMs;
            long ref = paused ? pauseStartNanos : System.nanoTime();
            return (long) ((ref - startNanos - pausedTotalNanos) / 1_000_000.0 * speed);
        } finally { lock.unlock(); }
    }

    public boolean isPaused() { return paused; }

    public void pause() {
        lock.lock();
        try {
            if (!paused && started) { paused = true; pauseStartNanos = System.nanoTime(); }
        } finally { lock.unlock(); }
    }

    public void resume() {
        lock.lock();
        try {
            if (paused) {
                pausedTotalNanos += System.nanoTime() - pauseStartNanos;
                paused = false;
                resumed.signalAll();            // wake every thread that is parked in awaitIfPaused()
            }
        } finally { lock.unlock(); }
    }

    /** Stops the clock permanently (simulation finished or stopped) so elapsed time stays fixed. */
    public long freeze() {
        long t = now();
        lock.lock();
        try { if (started && frozenAtMs < 0) frozenAtMs = t; resumed.signalAll(); paused = false; }
        finally { lock.unlock(); }
        return t;
    }

    /** Parks the calling thread while the simulation is paused. */
    public void awaitIfPaused() throws InterruptedException {
        lock.lockInterruptibly();
        try { while (paused) resumed.await(); }
        finally { lock.unlock(); }
    }

    /** Pause-aware sleep for {@code simMs} simulated milliseconds. */
    public void sleep(long simMs) throws InterruptedException {
        long end = now() + simMs;
        long rem;
        while ((rem = end - now()) > 0) {
            awaitIfPaused();
            Thread.sleep(Math.max(1, Math.min(40, (long) (rem / speed))));
        }
    }

    /** Formats simulation ms as mm:ss. */
    public static String mmss(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format("%02d:%02d", s / 60, s % 60);
    }

    /** Formats simulation ms as hh:mm:ss. */
    public static String hms(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format("%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
    }
}
