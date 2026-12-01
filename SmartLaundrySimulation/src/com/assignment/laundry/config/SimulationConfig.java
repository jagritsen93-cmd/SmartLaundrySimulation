package com.assignment.laundry.config;

/**
 * Central configuration for the simulation.
 *
 * The values marked "assignment" are the figures required by the brief
 * (50 customers, 6 washers, 4 dryers, 2 kiosks, 5% failures, owner called at 30
 * waiting customers). The Normal and Congested scenarios always run with these.
 * Only the "Custom Simulation" scenario may change them from the Settings page.
 *
 * Fields are volatile because the GUI (Event Dispatch Thread) writes them
 * between runs while simulation threads read them during a run.
 * A LaundrySimulation reads the counts once at construction, so a change only
 * takes effect for the next simulation object.
 */
public final class SimulationConfig {

    private SimulationConfig() {}

    // ── Resources (assignment) ──────────────────────────────────────────
    public static volatile int NUM_CUSTOMERS      = 50;
    public static volatile int NUM_WASHERS        = 6;
    public static volatile int NUM_DRYERS         = 4;
    public static volatile int NUM_PAYMENT_KIOSKS = 2;

    // ── Timings in simulated milliseconds (assignment) ──────────────────
    public static volatile int ARRIVAL_MIN_MS = 0;
    public static volatile int ARRIVAL_MAX_MS = 3000;
    /** false = every customer arrives after its own random 0-3s delay (original behaviour,
     *  produces the heavy queues the scenario is about); true = delays accumulate. */
    public static volatile boolean ARRIVAL_STAGGERED = false;

    public static volatile int WASH_MIN_MS    = 4000;
    public static volatile int WASH_MAX_MS    = 6000;
    public static volatile int DRY_MIN_MS     = 3000;
    public static volatile int DRY_MAX_MS     = 5000;
    public static volatile int PAYMENT_MIN_MS = 1000;
    public static volatile int PAYMENT_MAX_MS = 2000;

    public static volatile int PAYMENT_RETRY_MS = 2000;   // kiosk out of order after a failed payment
    public static volatile int REPAIR_DELAY_MS  = 3000;   // washer repair time after a failure
    public static volatile int OWNER_REPAIR_MS  = 5000;   // time the owner needs to fix both kiosks

    // ── Failure probabilities 0.0 - 1.0 (assignment: 5%) ────────────────
    public static volatile double WASHER_FAIL_PROB  = 0.05;
    public static volatile double PAYMENT_FAIL_PROB = 0.05;

    // ── Congestion scenario ─────────────────────────────────────────────
    /** Fixed by the assignment: the owner is called when this many customers wait for payment. */
    public static final int QUEUE_THRESHOLD = 30;
    /** Simulated ms after start at which both kiosks break in the congested scenario. */
    public static volatile int CONGESTION_TRIGGER_MS = 10_000;

    // ── Presentation ────────────────────────────────────────────────────
    /** Expected run length, only used for the "00:37 / 01:00" display in the header. */
    public static volatile int TARGET_DURATION_SEC = 60;
    /** Simulation speed multiplier (1 = real time). */
    public static volatile double SPEED = 1.0;

    /** Restore every value to the figures required by the assignment. */
    public static void applyAssignmentDefaults() {
        NUM_CUSTOMERS = 50; NUM_WASHERS = 6; NUM_DRYERS = 4; NUM_PAYMENT_KIOSKS = 2;
        ARRIVAL_MIN_MS = 0; ARRIVAL_MAX_MS = 3000; ARRIVAL_STAGGERED = false;
        WASH_MIN_MS = 4000; WASH_MAX_MS = 6000;
        DRY_MIN_MS = 3000;  DRY_MAX_MS = 5000;
        PAYMENT_MIN_MS = 1000; PAYMENT_MAX_MS = 2000;
        PAYMENT_RETRY_MS = 2000; REPAIR_DELAY_MS = 3000; OWNER_REPAIR_MS = 5000;
        WASHER_FAIL_PROB = 0.05; PAYMENT_FAIL_PROB = 0.05;
        CONGESTION_TRIGGER_MS = 10_000;
        TARGET_DURATION_SEC = 60;
        SPEED = 1.0;
    }

    /** True when every assignment-defined value is still at its required figure. */
    public static boolean matchesAssignment() {
        return NUM_CUSTOMERS == 50 && NUM_WASHERS == 6 && NUM_DRYERS == 4 && NUM_PAYMENT_KIOSKS == 2
                && ARRIVAL_MIN_MS == 0 && ARRIVAL_MAX_MS == 3000
                && WASH_MIN_MS == 4000 && WASH_MAX_MS == 6000
                && DRY_MIN_MS == 3000 && DRY_MAX_MS == 5000
                && PAYMENT_MIN_MS == 1000 && PAYMENT_MAX_MS == 2000
                && Math.abs(WASHER_FAIL_PROB - 0.05) < 1e-9 && Math.abs(PAYMENT_FAIL_PROB - 0.05) < 1e-9;
    }

    /** Clamp everything into ranges that cannot deadlock or break the scenario. */
    public static void validate(boolean congestedScenario) {
        NUM_CUSTOMERS      = clamp(NUM_CUSTOMERS, congestedScenario ? QUEUE_THRESHOLD + 5 : 1, 99);
        NUM_WASHERS        = clamp(NUM_WASHERS, 1, 12);
        NUM_DRYERS         = clamp(NUM_DRYERS, 1, 12);
        NUM_PAYMENT_KIOSKS = clamp(NUM_PAYMENT_KIOSKS, 1, 6);
        ARRIVAL_MIN_MS     = clamp(ARRIVAL_MIN_MS, 0, 10_000);
        ARRIVAL_MAX_MS     = clamp(ARRIVAL_MAX_MS, ARRIVAL_MIN_MS, 10_000);
        WASH_MIN_MS        = clamp(WASH_MIN_MS, 500, 20_000);
        WASH_MAX_MS        = clamp(WASH_MAX_MS, WASH_MIN_MS, 20_000);
        DRY_MIN_MS         = clamp(DRY_MIN_MS, 500, 20_000);
        DRY_MAX_MS         = clamp(DRY_MAX_MS, DRY_MIN_MS, 20_000);
        PAYMENT_MIN_MS     = clamp(PAYMENT_MIN_MS, 200, 10_000);
        PAYMENT_MAX_MS     = clamp(PAYMENT_MAX_MS, PAYMENT_MIN_MS, 10_000);
        WASHER_FAIL_PROB   = Math.max(0, Math.min(0.5, WASHER_FAIL_PROB));
        PAYMENT_FAIL_PROB  = Math.max(0, Math.min(0.5, PAYMENT_FAIL_PROB));
        // The outage must happen early enough for 30 customers to still be on their way to payment.
        CONGESTION_TRIGGER_MS = clamp(CONGESTION_TRIGGER_MS, 2_000, 20_000);
        TARGET_DURATION_SEC   = clamp(TARGET_DURATION_SEC, 10, 600);
        SPEED = Math.max(0.5, Math.min(8.0, SPEED));
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
