package com.assignment.laundry.threads;

import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.CustomerStats.Stage;
import com.assignment.laundry.model.Machine;
import com.assignment.laundry.model.SimulationStats;
import com.assignment.laundry.service.DryerService;
import com.assignment.laundry.service.PaymentService;
import com.assignment.laundry.service.WasherService;
import com.assignment.laundry.util.SimClock;
import com.assignment.laundry.util.SimEvent.Level;
import com.assignment.laundry.util.SimLogger;

/** One customer = one thread: arrive, wash (retry on breakdown), dry, pay, leave. */
public class CustomerThread implements Runnable {

    private final CustomerStats   cs;
    private final long            arrivalDelayMs;
    private final WasherService   washerService;
    private final DryerService    dryerService;
    private final PaymentService  paymentService;
    private final SimulationStats stats;
    private final SimClock        clock;

    public CustomerThread(CustomerStats cs,
                          long arrivalDelayMs,
                          WasherService washerService,
                          DryerService  dryerService,
                          PaymentService paymentService,
                          SimulationStats stats,
                          SimClock clock) {
        this.cs             = cs;
        this.arrivalDelayMs = arrivalDelayMs;
        this.washerService  = washerService;
        this.dryerService   = dryerService;
        this.paymentService = paymentService;
        this.stats          = stats;
        this.clock          = clock;
    }

    @Override
    public void run() {
        // Pool threads are anonymous; naming the thread after its customer makes every log line
        // show which thread is doing what (assignment requirement).
        Thread.currentThread().setName(cs.threadName());
        cs.thread = Thread.currentThread();

        try {
            // ── Arrival ────────────────────────────────────────────────
            if (arrivalDelayMs > 0) clock.sleep(arrivalDelayMs);
            cs.markArrived(clock.now());
            stats.customerArrived();
            SimLogger.log(Level.INFO, cs.customerId, "Arrived at laundry facility");

            // ── Wash (repeat until a wash completes without a breakdown) ──
            boolean washed = false;
            while (!washed) {
                Machine washer = washerService.acquire(cs);
                boolean ok = false;
                try {
                    ok = washerService.performWash(cs, washer);
                } finally {
                    // finally = the permit is returned even on breakdown or interruption (no leaked washers).
                    washerService.release(washer, ok);
                    if (ok) SimLogger.log(Level.INFO, cs.customerId, "Released " + washer);
                }
                if (ok) washed = true;
                else    SimLogger.log(Level.WARNING, cs.customerId,
                                "RETRYING - going back to the washer queue (retry #" + cs.washRetries + ")");
            }

            // ── Dry ────────────────────────────────────────────────────
            Machine dryer = dryerService.acquire(cs);
            boolean dried = false;
            try {
                dryerService.performDry(cs, dryer);
                dried = true;
            } finally {
                dryerService.release(dryer, dried);
            }
            SimLogger.log(Level.INFO, cs.customerId, "Released " + dryer);

            // ── Payment (queueing, kiosk use and retries are handled inside the service) ──
            paymentService.processPayment(cs);

            // ── Exit ───────────────────────────────────────────────────
            cs.exitTime = clock.now();
            cs.moveTo(Stage.COMPLETED, "—", cs.exitTime);
            stats.recordCompletion(cs);
            SimLogger.log(Level.SUCCESS, cs.customerId,
                    String.format("Customer COMPLETED (total %.1fs)", cs.totalTimeMs() / 1000.0));

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cs.moveTo(Stage.STOPPED, "—", clock.now());
            SimLogger.log(Level.WARNING, cs.customerId, "Interrupted - simulation stopped");
        } catch (RuntimeException e) {
            // Never let a thread die silently: report it so it is visible in the log.
            cs.moveTo(Stage.STOPPED, "—", clock.now());
            SimLogger.log(Level.ERROR, cs.customerId, "Unexpected error: " + e);
        }
    }
}
