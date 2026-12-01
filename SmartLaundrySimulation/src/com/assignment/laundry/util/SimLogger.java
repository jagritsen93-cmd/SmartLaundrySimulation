package com.assignment.laundry.util;

import java.util.Collection;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Thread-safe event bus between the simulation threads and the GUI.
 *
 * Customer threads are the producers and the Swing timer is the single consumer, which is
 * the classic producer/consumer problem, so a BlockingQueue is the right tool: producers never
 * touch Swing, and the GUI drains the queue in batches on the Event Dispatch Thread.
 * Every line carries the name of the thread that produced it (assignment requirement).
 */
public final class SimLogger {

    private SimLogger() {}

    private static final LinkedBlockingQueue<SimEvent> FEED = new LinkedBlockingQueue<>(50_000);
    private static final ConcurrentLinkedQueue<String> LOG_QUEUE = new ConcurrentLinkedQueue<>();
    private static final AtomicBoolean CONSOLE = new AtomicBoolean(true);
    private static volatile SimClock clock;

    /** Called when a run starts so event timestamps use that run's clock. */
    public static void attach(SimClock c) { clock = c; }

    public static void setConsoleEnabled(boolean on) { CONSOLE.set(on); }

    /** Forget everything logged by a previous run. */
    public static void clear() { FEED.clear(); LOG_QUEUE.clear(); }

    private static long now() { SimClock c = clock; return c == null ? 0 : c.now(); }

    // ── Customer events: the thread name is taken from the calling thread ──
    public static void log(SimEvent.Level level, int customerId, String message) {
        publish(new SimEvent(now(), level, customerId, Thread.currentThread().getName(), message));
    }

    // ── System events (no customer) ─────────────────────────────────────
    public static void system(SimEvent.Level level, String threadName, String message) {
        publish(new SimEvent(now(), level, -1, threadName, message));
    }

    // ── Original string API, kept for compatibility ─────────────────────
    public static void log(String message) { system(SimEvent.Level.INFO, "SYSTEM", message); }

    public static void log(int customerId, String threadName, String event) {
        publish(new SimEvent(now(), SimEvent.Level.INFO, customerId, threadName, event));
    }

    public static void log(int customerId, String threadName, String event, String machineId) {
        publish(new SimEvent(now(), SimEvent.Level.INFO, customerId, threadName, event + " → " + machineId));
    }

    private static void publish(SimEvent e) {
        FEED.offer(e);                       // never blocks a simulation thread; drops only if the GUI is gone
        String line = e.format();
        LOG_QUEUE.offer(line);
        if (CONSOLE.get()) System.out.println(line);
    }

    /** Moves up to {@code max} pending events into {@code sink}. Called from the GUI timer. */
    public static int drain(Collection<SimEvent> sink, int max) { return FEED.drainTo(sink, max); }

    public static ConcurrentLinkedQueue<String> getLogQueue() { return LOG_QUEUE; }
}
