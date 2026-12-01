package com.assignment.laundry.util;

/** One line of the live event log. Immutable, so it can be passed between threads freely. */
public final class SimEvent {

    public enum Level { INFO, SUCCESS, WAITING, WARNING, ERROR }

    public final long   simMs;
    public final Level  level;
    /** Customer id, or -1 for system events (simulation start, owner, kiosks...). */
    public final int    customerId;
    public final String thread;
    public final String message;

    public SimEvent(long simMs, Level level, int customerId, String thread, String message) {
        this.simMs = simMs; this.level = level; this.customerId = customerId;
        this.thread = thread; this.message = message;
    }

    public String time() { return SimClock.hms(simMs); }

    /** Console / export format: [00:00:34] [Thread-C15] Acquired Washer-3 */
    public String format() { return "[" + time() + "] [" + thread + "] " + message; }

    @Override public String toString() { return format(); }
}
