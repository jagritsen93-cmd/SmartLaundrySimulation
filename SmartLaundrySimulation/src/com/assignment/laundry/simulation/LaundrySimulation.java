package com.assignment.laundry.simulation;

import com.assignment.laundry.config.SimulationConfig;
import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.Machine;
import com.assignment.laundry.model.MachineState;
import com.assignment.laundry.model.SimulationStats;
import com.assignment.laundry.service.DryerService;
import com.assignment.laundry.service.PaymentService;
import com.assignment.laundry.service.WasherService;
import com.assignment.laundry.threads.CustomerThread;
import com.assignment.laundry.util.SimClock;
import com.assignment.laundry.util.SimEvent.Level;
import com.assignment.laundry.util.SimLogger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Owns one run of the simulation: the shared services, the 50 customer threads and the controls
 * (start / pause / resume / stop). Create a new instance for every run.
 */
public class LaundrySimulation {

    public enum State { IDLE, RUNNING, PAUSED, STOPPED, COMPLETED }

    private final SimClock        clock;
    private final WasherService   washerService;
    private final DryerService    dryerService;
    private final PaymentService  paymentService;
    private final SimulationStats stats;
    private final List<CustomerStats> customers;
    private final CopyOnWriteArrayList<Sample> samples = new CopyOnWriteArrayList<>();

    private ExecutorService          executor;
    private ScheduledExecutorService sampler;
    private Thread                   congestionThread;
    private final CountDownLatch     finished = new CountDownLatch(1);
    // State machine changed with compareAndSet so start/pause/stop calls from different threads cannot interleave badly.
    private final AtomicReference<State> state = new AtomicReference<>(State.IDLE);
    private volatile long endMs = -1;

    /** When true both kiosks fail during the run (congested scenario). */
    private boolean congestionEnabled = false;

    public LaundrySimulation() {
        this.clock          = new SimClock(SimulationConfig.SPEED);
        this.stats          = new SimulationStats();
        this.washerService  = new WasherService(stats, clock);
        this.dryerService   = new DryerService(stats, clock);
        this.paymentService = new PaymentService(stats, clock);

        List<CustomerStats> list = new ArrayList<>();
        for (int i = 1; i <= SimulationConfig.NUM_CUSTOMERS; i++) list.add(new CustomerStats(i));
        this.customers = Collections.unmodifiableList(list);
    }

    public void setCongestionEnabled(boolean enabled) { this.congestionEnabled = enabled; }
    public boolean isCongestionEnabled()              { return congestionEnabled; }

    // ═════════════════════════════════════════════════════════════════════
    // Controls
    // ═════════════════════════════════════════════════════════════════════
    public void start() {
        if (!state.compareAndSet(State.IDLE, State.RUNNING)) return;
        SimLogger.clear();
        SimLogger.attach(clock);
        clock.start();

        // One thread per customer (assignment), daemon so a closed window never keeps the JVM alive.
        executor = Executors.newFixedThreadPool(SimulationConfig.NUM_CUSTOMERS, r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        });

        SimLogger.system(Level.INFO, "SYSTEM", "=== Smart Laundry Facility Simulation STARTED ===");
        SimLogger.system(Level.INFO, "SYSTEM", "Customers: " + SimulationConfig.NUM_CUSTOMERS +
                " | Washers: " + SimulationConfig.NUM_WASHERS +
                " | Dryers: " + SimulationConfig.NUM_DRYERS +
                " | Kiosks: " + SimulationConfig.NUM_PAYMENT_KIOSKS +
                (congestionEnabled ? " | CONGESTED SCENARIO" : ""));

        long cumulative = 0;
        for (CustomerStats cs : customers) {
            long gap = ThreadLocalRandom.current()
                    .nextLong(SimulationConfig.ARRIVAL_MIN_MS, SimulationConfig.ARRIVAL_MAX_MS + 1);
            // Original behaviour: each customer waits its own 0-3s. Staggered: gaps add up.
            long arrivalDelay = SimulationConfig.ARRIVAL_STAGGERED ? (cumulative += gap) : gap;
            executor.submit(new CustomerThread(cs, arrivalDelay,
                    washerService, dryerService, paymentService, stats, clock));
        }
        executor.shutdown();      // no new tasks; the 50 submitted ones keep running

        if (congestionEnabled) scheduleCongestion();
        startSampler();
        monitorCompletion();
    }

    public void pause() {
        if (state.compareAndSet(State.RUNNING, State.PAUSED)) {
            clock.pause();                               // every sleeping thread parks on the clock's Condition
            SimLogger.system(Level.WARNING, "SYSTEM", "Simulation PAUSED");
        }
    }

    public void resume() {
        if (state.compareAndSet(State.PAUSED, State.RUNNING)) {
            clock.resume();
            SimLogger.system(Level.INFO, "SYSTEM", "Simulation RESUMED");
        }
    }

    /** Stops the run: every customer thread is interrupted and releases what it holds. */
    public void stop() {
        State s = state.get();
        if (s != State.RUNNING && s != State.PAUSED) return;
        if (!state.compareAndSet(s, State.STOPPED)) return;
        endMs = clock.freeze();
        if (executor != null) executor.shutdownNow();    // interrupts every blocked / sleeping customer
        if (congestionThread != null) congestionThread.interrupt();
        paymentService.shutdown();
        if (sampler != null) sampler.shutdownNow();
        SimLogger.system(Level.WARNING, "SYSTEM", "Simulation STOPPED by user");
        finished.countDown();
    }

    /** Stops the run and waits briefly for the threads to unwind. Create a new instance afterwards. */
    public void reset() {
        stop();
        try {
            if (executor != null) executor.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public boolean awaitCompletion(long timeoutMs) throws InterruptedException {
        return finished.await(timeoutMs, TimeUnit.MILLISECONDS);
    }

    // ═════════════════════════════════════════════════════════════════════
    // Scenario + demo helpers
    // ═════════════════════════════════════════════════════════════════════
    private void scheduleCongestion() {
        congestionThread = new Thread(() -> {
            try {
                clock.sleep(SimulationConfig.CONGESTION_TRIGGER_MS);
                paymentService.triggerBothFail();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "CongestionTrigger");
        congestionThread.setDaemon(true);
        congestionThread.start();
    }

    /** Breaks both kiosks right now (used by the demo button). */
    public boolean triggerKioskOutage() {
        State s = state.get();
        return (s == State.RUNNING) && paymentService.triggerBothFail();
    }

    /** Makes one washer that is currently washing break down. */
    public boolean injectWasherFailure() { return state.get() == State.RUNNING && washerService.injectFailure(); }

    /** Makes one payment that is currently being processed fail. */
    public boolean injectPaymentFailure() { return state.get() == State.RUNNING && paymentService.injectFailure(); }

    // ═════════════════════════════════════════════════════════════════════
    // Monitoring
    // ═════════════════════════════════════════════════════════════════════
    private void monitorCompletion() {
        Thread monitor = new Thread(() -> {
            try {
                // Returns when all customer threads are done (or were interrupted by stop()).
                if (!executor.awaitTermination(30, TimeUnit.MINUTES)) return;
                if (state.compareAndSet(State.RUNNING, State.COMPLETED)
                        || state.compareAndSet(State.PAUSED, State.COMPLETED)) {
                    endMs = clock.freeze();
                    takeSample();
                    if (sampler != null) sampler.shutdownNow();
                    printSummary();
                    finished.countDown();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "SimMonitor");
        monitor.setDaemon(true);
        monitor.start();
    }

    private void startSampler() {
        sampler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "MetricsSampler");
            t.setDaemon(true);
            return t;
        });
        long periodRealMs = Math.max(100, (long) (1000 / clock.speed()));
        sampler.scheduleAtFixedRate(() -> {
            try { if (!clock.isPaused()) takeSample(); } catch (RuntimeException ignored) { }
        }, 0, periodRealMs, TimeUnit.MILLISECONDS);
    }

    private void takeSample() {
        int w = busy(washerService.getMachines()), d = busy(dryerService.getMachines()), k = busy(paymentService.getKiosks());
        int arrived = stats.getTotalArrived(), served = stats.getTotalServed();
        samples.add(new Sample(clock.now(), served, Math.max(0, arrived - served), w, d, k,
                washerService.getQueue().size(), dryerService.getQueue().size(), paymentService.getQueue().size(),
                stats.getTotalWasherFailures(), stats.getTotalPayFailures()));
    }

    private static int busy(Machine[] ms) {
        int n = 0;
        for (Machine m : ms) if (m.getState() == MachineState.BUSY) n++;
        return n;
    }

    private void printSummary() {
        long elapsed = endMs;
        String line = "─".repeat(60);
        SimLogger.system(Level.INFO, "SYSTEM", line);
        SimLogger.system(Level.SUCCESS, "SYSTEM", "=== SIMULATION COMPLETE ===");
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Total runtime          : %.1f s", elapsed / 1000.0));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Total customers served : %d", stats.getTotalServed()));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Avg completion time    : %.2f s", stats.avgCompletionMs() / 1000));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Avg wash wait          : %.2f s", stats.avgWashWaitMs()   / 1000));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Avg dry wait           : %.2f s", stats.avgDryWaitMs()    / 1000));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Avg payment wait       : %.2f s", stats.avgPayWaitMs()    / 1000));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Avg wash duration      : %.2f s", stats.avgWashMs()       / 1000));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Avg dry duration       : %.2f s", stats.avgDryMs()        / 1000));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Avg payment duration   : %.2f s", stats.avgPayMs()        / 1000));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Max concurrent washers : %d", stats.getMaxConcurrentWashers()));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Max concurrent dryers  : %d", stats.getMaxConcurrentDryers()));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Max washing queue      : %d", stats.getMaxWashQueueLength()));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Max drying queue       : %d", stats.getMaxDryQueueLength()));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Max payment queue      : %d", stats.getMaxPaymentQueueLength()));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Total washer failures  : %d", stats.getTotalWasherFailures()));
        SimLogger.system(Level.INFO, "SYSTEM", String.format("Total payment failures : %d", stats.getTotalPayFailures()));
        SimLogger.system(Level.INFO, "SYSTEM", line);
    }

    // ── Accessors for GUI ─────────────────────────────────────────────────
    public WasherService   getWasherService()   { return washerService; }
    public DryerService    getDryerService()    { return dryerService; }
    public PaymentService  getPaymentService()  { return paymentService; }
    public SimulationStats getStats()           { return stats; }
    public SimClock        getClock()           { return clock; }
    public List<CustomerStats> getCustomers()   { return customers; }
    public List<Sample>    getSamples()         { return samples; }
    public State           getState()           { return state.get(); }
    public boolean         isRunning()          { State s = state.get(); return s == State.RUNNING || s == State.PAUSED; }
    public boolean         isPaused()           { return state.get() == State.PAUSED; }
    /** Simulation ms since start; frozen once the run has finished or been stopped. */
    public long            elapsedMs()          { return endMs >= 0 ? endMs : clock.now(); }
}
