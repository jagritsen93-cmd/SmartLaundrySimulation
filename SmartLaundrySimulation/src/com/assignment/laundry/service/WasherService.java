package com.assignment.laundry.service;

import com.assignment.laundry.config.SimulationConfig;
import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.CustomerStats.Stage;
import com.assignment.laundry.model.Machine;
import com.assignment.laundry.model.SimulationStats;
import com.assignment.laundry.model.WaitQueue;
import com.assignment.laundry.util.SimClock;
import com.assignment.laundry.util.SimEvent.Level;
import com.assignment.laundry.util.SimLogger;

import java.util.concurrent.ThreadLocalRandom;

/** The six washing machines. Washers can break down; the customer then retries. */
public class WasherService {

    private final MachinePool     pool;
    private final SimulationStats stats;
    private final SimClock        clock;

    public WasherService(SimulationStats stats, SimClock clock) {
        this.stats = stats;
        this.clock = clock;
        // Semaphore limits access to the washing machines: only NUM_WASHERS customers can wash at once.
        this.pool  = new MachinePool(Machine.Type.WASHER, SimulationConfig.NUM_WASHERS, "Washing queue", clock);
    }

    public Machine acquire(CustomerStats cs) throws InterruptedException {
        cs.moveTo(cs.washRetries > 0 ? Stage.WASH_RETRY : Stage.WASH_QUEUE, "—", clock.now());
        SimLogger.log(Level.WAITING, cs.customerId, "Waiting for washer...");
        stats.updateWashQueueLength(pool.getQueue().size() + 1);
        long waitStart = clock.now();

        Machine washer = pool.acquire(cs);

        stats.washerAcquired();                       // atomic counter -> safe "max concurrent washers"
        cs.washWaitMs += clock.now() - waitStart;
        SimLogger.log(Level.INFO, cs.customerId, "Acquired " + washer);
        return washer;
    }

    /**
     * Runs one wash cycle. Returns true when the wash finished, false when the washer broke down
     * (the customer must then queue for another washer). The caller always releases the machine.
     */
    public boolean performWash(CustomerStats cs, Machine machine) throws InterruptedException {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        long durationMs = rnd.nextLong(SimulationConfig.WASH_MIN_MS, SimulationConfig.WASH_MAX_MS + 1);
        // The breakdown (if any) happens part-way through the cycle, so the failure is visible while washing.
        boolean willFail = rnd.nextDouble() < SimulationConfig.WASHER_FAIL_PROB;
        long failAtMs = willFail ? (long) (durationMs * rnd.nextDouble(0.3, 0.9)) : Long.MAX_VALUE;

        long start = clock.now();
        machine.beginCycle(start, durationMs);
        cs.washStartTime = start;
        cs.moveTo(Stage.WASHING, machine.toString(), start);
        SimLogger.log(Level.INFO, cs.customerId,
                String.format("Started washing at %s (%.1fs)", machine, durationMs / 1000.0));

        boolean halfLogged = false;
        long elapsed;
        while ((elapsed = clock.now() - start) < durationMs) {
            if (elapsed >= failAtMs || machine.consumeForcedFailure()) {
                handleBreakdown(cs, machine);
                return false;
            }
            machine.setProgress((int) (elapsed * 100 / durationMs));
            if (!halfLogged && elapsed * 2 >= durationMs) {
                halfLogged = true;
                SimLogger.log(Level.INFO, cs.customerId, "Washing 50% at " + machine);
            }
            clock.sleep(50);
        }
        machine.setProgress(100);
        cs.washEndTime = clock.now();
        SimLogger.log(Level.SUCCESS, cs.customerId, "Washing completed at " + machine);
        return true;
    }

    private void handleBreakdown(CustomerStats cs, Machine machine) throws InterruptedException {
        stats.recordWasherFailure();
        cs.washRetries++;
        long repair = SimulationConfig.REPAIR_DELAY_MS;
        long shown  = Math.min(1200, repair);

        machine.fail(clock.now(), shown, "MACHINE FAILURE");
        SimLogger.log(Level.ERROR, cs.customerId, "MACHINE FAILURE at " + machine + " - wash aborted");
        clock.sleep(shown);

        // The machine stays out of service (permit still held) while it is repaired,
        // so no other customer can be given a broken washer.
        machine.retrying(clock.now(), repair - shown, "RETRYING");
        SimLogger.log(Level.WARNING, cs.customerId,
                machine + " under repair - customer RETRYING");
        clock.sleep(repair - shown);
    }

    public void release(Machine machine, boolean completed) {
        stats.washerReleased();
        pool.release(machine, completed);
    }

    public boolean injectFailure()     { return pool.injectFailure(); }
    public Machine[] getMachines()     { return pool.getMachines(); }
    public WaitQueue getQueue()        { return pool.getQueue(); }
}
