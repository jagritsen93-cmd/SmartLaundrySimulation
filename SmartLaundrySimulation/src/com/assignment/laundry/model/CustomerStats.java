package com.assignment.laundry.model;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Everything known about one customer. Written only by that customer's own thread and
 * read by the GUI / statistics, so every field is volatile (safe publication without locks).
 * All times are simulation milliseconds from the simulation clock.
 */
public class CustomerStats {

    public enum Stage {
        SCHEDULED("Not arrived", "PENDING"),
        WASH_QUEUE("Washer queue", "WAITING"),
        WASHING("Washing", "ACTIVE"),
        WASH_RETRY("Wash retry", "RETRYING"),
        DRY_QUEUE("Dryer queue", "WAITING"),
        DRYING("Drying", "ACTIVE"),
        PAY_QUEUE("Payment queue", "WAITING"),
        PAYING("Payment", "PROCESSING"),
        PAY_RETRY("Payment retry", "RETRYING"),
        COMPLETED("Completed", "DONE"),
        STOPPED("Stopped", "STOPPED");

        public final String label;
        public final String status;
        Stage(String label, String status) { this.label = label; this.status = status; }

        public boolean isQueue() {
            return this == WASH_QUEUE || this == DRY_QUEUE || this == PAY_QUEUE
                    || this == WASH_RETRY || this == PAY_RETRY;
        }
        public boolean isActive() { return this != SCHEDULED && this != COMPLETED && this != STOPPED; }
    }

    /** One step of the customer's journey through the facility. */
    public record Step(long atMs, Stage stage, String resource) {}

    public final int customerId;

    public volatile long arrivalTime = -1;   // -1 until the customer has actually arrived
    public volatile long washStartTime, washEndTime;
    public volatile long dryStartTime,  dryEndTime;
    public volatile long payStartTime,  payEndTime;
    public volatile long exitTime;

    // Accumulated wait durations
    public volatile long washWaitMs, dryWaitMs, payWaitMs;

    public volatile int washRetries, payRetries;

    // Live state for the GUI
    public volatile Stage  stage    = Stage.SCHEDULED;
    public volatile String resource = "—";
    public volatile long   queuedSinceMs = -1;
    public volatile Thread thread;
    public final CopyOnWriteArrayList<Step> journey = new CopyOnWriteArrayList<>();

    public CustomerStats(int customerId) { this.customerId = customerId; }

    /** Display name of the thread, e.g. "Thread-C07". */
    public String threadName() { return "Thread-" + id(); }
    public String id()         { return String.format("C%02d", customerId); }

    public void markArrived(long now) { arrivalTime = now; }

    /** Records a stage change (called by the customer's own thread). */
    public void moveTo(Stage s, String res, long now) {
        stage    = s;
        resource = res == null ? "—" : res;
        queuedSinceMs = s.isQueue() ? now : -1;
        journey.add(new Step(now, s, resource));
    }

    public long totalTimeMs()  { return exitTime > 0 && arrivalTime >= 0 ? exitTime - arrivalTime : 0; }
    public long washDurationMs() { return washEndTime > washStartTime ? washEndTime - washStartTime : 0; }
    public long dryDurationMs()  { return dryEndTime  > dryStartTime  ? dryEndTime  - dryStartTime  : 0; }
    public long payDurationMs()  { return payEndTime  > payStartTime  ? payEndTime  - payStartTime  : 0; }

    /** Total time spent waiting so far, including the queue the customer is in right now. */
    public long waitingSoFarMs(long now) {
        long w = washWaitMs + dryWaitMs + payWaitMs;
        long since = queuedSinceMs;
        if (stage.isQueue() && since >= 0) w += Math.max(0, now - since);
        return w;
    }

    public long totalSoFarMs(long now) {
        if (arrivalTime < 0) return 0;
        return exitTime > 0 ? exitTime - arrivalTime : Math.max(0, now - arrivalTime);
    }
}
