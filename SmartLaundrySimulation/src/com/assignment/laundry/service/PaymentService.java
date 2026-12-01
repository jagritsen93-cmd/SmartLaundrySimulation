package com.assignment.laundry.service;

import com.assignment.laundry.config.SimulationConfig;
import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.CustomerStats.Stage;
import com.assignment.laundry.model.Machine;
import com.assignment.laundry.model.MachineState;
import com.assignment.laundry.model.SimulationStats;
import com.assignment.laundry.model.WaitQueue;
import com.assignment.laundry.util.SimClock;
import com.assignment.laundry.util.SimEvent.Level;
import com.assignment.laundry.util.SimLogger;

import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The two payment kiosks, including the congestion scenario.
 *
 * Normal operation: a fair Semaphore(2) lets two customers pay at once; a payment can fail
 * (5%), which puts that kiosk out of order for PAYMENT_RETRY_MS and makes the customer retry.
 *
 * Congestion scenario: both kiosks break for the day. Customers pile up in the payment queue.
 * When QUEUE_THRESHOLD (30) customers are waiting, the owner is called, repairs the kiosks
 * and every waiting customer is released through a Condition.
 */
public class PaymentService {

    public enum CongestionPhase { NONE, KIOSKS_OFFLINE, OWNER_CALLED, RESOLVED }

    private final Machine[]       kiosks;
    private final Semaphore       semaphore;       // how many customers may use kiosks at once
    private final ReentrantLock   kioskLock = new ReentrantLock();   // guards kiosk selection + outage flag
    private final SimulationStats stats;
    private final SimClock        clock;
    private final WaitQueue       paymentQueue = new WaitQueue("Payment queue");

    // ── Outage / owner state ────────────────────────────────────────────
    private final AtomicBoolean   outOfService = new AtomicBoolean(false);
    private final AtomicBoolean   ownerCalled  = new AtomicBoolean(false);
    private final ReentrantLock   repairLock   = new ReentrantLock();
    private final Condition       repairDone   = repairLock.newCondition();
    /** Customers that still have to pay. If all of them are waiting, the queue cannot grow any more. */
    private final AtomicInteger   paymentsPending = new AtomicInteger(SimulationConfig.NUM_CUSTOMERS);
    private Thread                ownerThread;

    private volatile CongestionPhase phase = CongestionPhase.NONE;
    private volatile String ownerReason    = "";
    private volatile long   outageStartMs  = -1;
    private volatile long   ownerCalledMs  = -1;
    private volatile int    queueAtOwnerCall = 0;

    public PaymentService(SimulationStats stats, SimClock clock) {
        this.stats  = stats;
        this.clock  = clock;
        this.kiosks = new Machine[SimulationConfig.NUM_PAYMENT_KIOSKS];
        // fair semaphore, one permit per kiosk -> never more than NUM_PAYMENT_KIOSKS customers paying.
        this.semaphore = new Semaphore(SimulationConfig.NUM_PAYMENT_KIOSKS, true);
        for (int i = 0; i < kiosks.length; i++) kiosks[i] = new Machine(i + 1, Machine.Type.PAYMENT);
    }

    // ═════════════════════════════════════════════════════════════════════
    // Customer side
    // ═════════════════════════════════════════════════════════════════════
    public void processPayment(CustomerStats cs) throws InterruptedException {
        boolean paid = false;
        long queuedAt = enterQueue(cs, false);
        try {
            while (!paid) {
                awaitKiosksOnline(cs);               // blocks here while both kiosks are down

                semaphore.acquire();                 // blocks while both kiosks are in use
                Machine kiosk = claimKiosk(cs.customerId);
                if (kiosk == null) {                 // the outage started while we were waiting for a permit
                    semaphore.release();
                    continue;
                }
                paymentQueue.leave(cs.customerId);
                cs.payWaitMs += clock.now() - queuedAt;

                paid = useKiosk(cs, kiosk);
                if (!paid) queuedAt = enterQueue(cs, true);   // payment failed -> back of the queue
            }
        } finally {
            paymentQueue.leave(cs.customerId);       // no-op normally; cleans up when interrupted
        }
    }

    private long enterQueue(CustomerStats cs, boolean retry) {
        long now = clock.now();
        cs.moveTo(retry ? Stage.PAY_RETRY : Stage.PAY_QUEUE, "—", now);
        int q = paymentQueue.enter(cs.customerId, now);
        stats.updatePaymentQueueLength(q);
        SimLogger.log(Level.WAITING, cs.customerId, retry
                ? "Back in payment queue to retry (queue=" + q + ")"
                : "Waiting for payment...");
        evaluateOwnerCall();
        return now;
    }

    /** Parks the customer on a Condition while the kiosks are out of service. */
    private void awaitKiosksOnline(CustomerStats cs) throws InterruptedException {
        if (!outOfService.get()) return;
        SimLogger.log(Level.WAITING, cs.customerId,
                "Kiosks OFFLINE - waiting in payment queue (queue=" + paymentQueue.size() + ")");
        evaluateOwnerCall();
        repairLock.lock();
        try {
            // Re-check the predicate in a loop: protects against spurious wake-ups.
            while (outOfService.get()) repairDone.await();
        } finally {
            repairLock.unlock();
        }
    }

    /** Critical section: pick a free kiosk, unless the outage began in the meantime. */
    private Machine claimKiosk(int customerId) {
        kioskLock.lock();
        try {
            if (outOfService.get()) return null;
            for (Machine m : kiosks) {
                if (m.getState() == MachineState.AVAILABLE) {
                    m.claim(customerId, clock.now());
                    return m;
                }
            }
            return null;
        } finally {
            kioskLock.unlock();
        }
    }

    /** Uses a claimed kiosk. Returns true if the payment succeeded, false if it failed and must be retried. */
    private boolean useKiosk(CustomerStats cs, Machine kiosk) throws InterruptedException {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        boolean success = false;
        try {
            long durationMs = rnd.nextLong(SimulationConfig.PAYMENT_MIN_MS, SimulationConfig.PAYMENT_MAX_MS + 1);
            long start = clock.now();
            kiosk.beginCycle(start, durationMs);
            cs.payStartTime = start;
            cs.moveTo(Stage.PAYING, kiosk.toString(), start);
            SimLogger.log(Level.INFO, cs.customerId, "Acquired " + kiosk);
            SimLogger.log(Level.INFO, cs.customerId,
                    String.format("Processing payment at %s (%.1fs)", kiosk, durationMs / 1000.0));

            boolean forced = false;
            long elapsed;
            while ((elapsed = clock.now() - start) < durationMs) {
                if (kiosk.consumeForcedFailure()) { forced = true; break; }
                kiosk.setProgress((int) (elapsed * 100 / durationMs));
                clock.sleep(50);
            }
            kiosk.setProgress(100);

            if (!forced && rnd.nextDouble() >= SimulationConfig.PAYMENT_FAIL_PROB) {
                cs.payEndTime = clock.now();
                success = true;
                SimLogger.log(Level.SUCCESS, cs.customerId, "Payment successful at " + kiosk);
                return true;
            }

            // Payment failure: the kiosk is out of order for a moment and the customer retries.
            stats.recordPayFailure();
            cs.payRetries++;
            long retryMs = SimulationConfig.PAYMENT_RETRY_MS;
            kiosk.fail(clock.now(), retryMs, "PAYMENT FAILURE");
            SimLogger.log(Level.ERROR, cs.customerId, String.format(
                    "PAYMENT FAILURE at %s, retry in %.0fs", kiosk, retryMs / 1000.0));
            clock.sleep(retryMs);
            return false;
        } finally {
            releaseKiosk(kiosk, success);            // always give the permit back, even if interrupted
        }
    }

    private void releaseKiosk(Machine kiosk, boolean completed) {
        kioskLock.lock();
        try {
            // If the outage began while this customer was paying, the kiosk goes offline instead of free.
            kiosk.release(clock.now(), completed, outOfService.get());
        } finally {
            kioskLock.unlock();
        }
        if (completed) paymentsPending.decrementAndGet();
        semaphore.release();
        if (outOfService.get()) evaluateOwnerCall();
    }

    // ═════════════════════════════════════════════════════════════════════
    // Congestion scenario
    // ═════════════════════════════════════════════════════════════════════

    /** Both kiosks break "for the day". Returns false if they are already down. */
    public boolean triggerBothFail() {
        long now = clock.now();
        kioskLock.lock();
        try {
            // Setting the flag and updating the kiosks in ONE critical section means claimKiosk()
            // either sees the outage or has already claimed a kiosk - never something in between.
            if (outOfService.get()) return false;
            outOfService.set(true);
            ownerCalled.set(false);
            for (Machine m : kiosks) {
                // Only an idle kiosk can be switched off here. A kiosk that is BUSY (or FAILED and
                // counting down) is still owned by a customer thread; it goes offline when that thread
                // releases it. Touching it here could let two customers end up on the same kiosk.
                if (m.getState() == MachineState.AVAILABLE) m.offline(now, "OFFLINE");
            }
            outageStartMs = now;
            ownerCalledMs = -1;
            ownerReason   = "";
            phase = CongestionPhase.KIOSKS_OFFLINE;
        } finally {
            kioskLock.unlock();
        }
        SimLogger.system(Level.ERROR, "CongestionTrigger",
                "CONGESTION: both payment kiosks FAILED - offline until the owner repairs them");
        evaluateOwnerCall();
        return true;
    }

    /**
     * Calls the owner (exactly once per outage) when the payment queue reaches the threshold.
     * compareAndSet makes sure that if 30 threads notice the full queue at the same moment,
     * only one of them starts the repair.
     */
    private void evaluateOwnerCall() {
        if (!outOfService.get()) return;
        int q = paymentQueue.size();
        boolean thresholdReached = q >= SimulationConfig.QUEUE_THRESHOLD;
        // Safety net for custom runs: if every customer who still has to pay is already queued,
        // the queue can never grow to the threshold and nobody would ever call the owner.
        boolean everyoneWaiting = q > 0 && q >= paymentsPending.get();
        if ((thresholdReached || everyoneWaiting) && ownerCalled.compareAndSet(false, true)) {
            startOwnerRepair(q, thresholdReached);
        }
    }

    private void startOwnerRepair(int queueSize, boolean thresholdReached) {
        ownerReason = thresholdReached
                ? "Payment queue reached " + SimulationConfig.QUEUE_THRESHOLD + " customers"
                : "All " + queueSize + " remaining customers are waiting for payment";
        queueAtOwnerCall = queueSize;
        ownerCalledMs    = clock.now();
        phase            = CongestionPhase.OWNER_CALLED;
        SimLogger.system(Level.WARNING, "Owner",
                "OWNER CALLED - " + ownerReason + " (queue=" + queueSize + "). Repairing kiosks...");

        Thread t = new Thread(() -> {
            try {
                clock.sleep(SimulationConfig.OWNER_REPAIR_MS);
                long now = clock.now();
                kioskLock.lock();
                try {
                    for (Machine m : kiosks) if (m.getState() == MachineState.OFFLINE) m.release(now, false);
                    outOfService.set(false);         // after this, claimKiosk() works again
                } finally {
                    kioskLock.unlock();
                }
                phase = CongestionPhase.RESOLVED;
                SimLogger.system(Level.SUCCESS, "Owner", "OWNER repaired both kiosks - payments resume");
                repairLock.lock();
                try { repairDone.signalAll(); }       // wake every customer parked in awaitKiosksOnline()
                finally { repairLock.unlock(); }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "OwnerRepairThread");
        t.setDaemon(true);
        ownerThread = t;
        t.start();
    }

    /** Called when the simulation is stopped so the owner thread does not outlive it. */
    public void shutdown() {
        Thread t = ownerThread;
        if (t != null) t.interrupt();
    }

    // ── Demo helper ─────────────────────────────────────────────────────
    public boolean injectFailure() {
        kioskLock.lock();
        try {
            for (Machine m : kiosks) if (m.requestForcedFailure()) return true;
            return false;
        } finally {
            kioskLock.unlock();
        }
    }

    // ── Accessors for the GUI ───────────────────────────────────────────
    public Machine[]       getKiosks()        { return kiosks; }
    public WaitQueue       getQueue()         { return paymentQueue; }
    public int             getWaitingQueue()  { return paymentQueue.size(); }
    public boolean         isBothFailed()     { return outOfService.get(); }
    public CongestionPhase getPhase()         { return phase; }
    public String          getOwnerReason()   { return ownerReason; }
    public long            getOutageStartMs() { return outageStartMs; }
    public long            getOwnerCalledMs() { return ownerCalledMs; }
    public int             getQueueAtOwnerCall() { return queueAtOwnerCall; }
}
