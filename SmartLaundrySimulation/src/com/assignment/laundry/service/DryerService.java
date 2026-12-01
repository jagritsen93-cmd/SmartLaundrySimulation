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

/** The four dryers. Same pooling mechanism as the washers; dryers do not fail in this model. */
public class DryerService {

    private final MachinePool     pool;
    private final SimulationStats stats;
    private final SimClock        clock;

    public DryerService(SimulationStats stats, SimClock clock) {
        this.stats = stats;
        this.clock = clock;
        // Semaphore limits access to the dryers: only NUM_DRYERS customers can dry at once.
        this.pool  = new MachinePool(Machine.Type.DRYER, SimulationConfig.NUM_DRYERS, "Drying queue", clock);
    }

    public Machine acquire(CustomerStats cs) throws InterruptedException {
        cs.moveTo(Stage.DRY_QUEUE, "—", clock.now());
        SimLogger.log(Level.WAITING, cs.customerId, "Waiting for dryer...");
        stats.updateDryQueueLength(pool.getQueue().size() + 1);
        long waitStart = clock.now();

        Machine dryer = pool.acquire(cs);

        stats.dryerAcquired();
        cs.dryWaitMs = clock.now() - waitStart;
        SimLogger.log(Level.INFO, cs.customerId, "Acquired " + dryer);
        return dryer;
    }

    public void performDry(CustomerStats cs, Machine machine) throws InterruptedException {
        long durationMs = ThreadLocalRandom.current()
                .nextLong(SimulationConfig.DRY_MIN_MS, SimulationConfig.DRY_MAX_MS + 1);

        long start = clock.now();
        machine.beginCycle(start, durationMs);
        cs.dryStartTime = start;
        cs.moveTo(Stage.DRYING, machine.toString(), start);
        SimLogger.log(Level.INFO, cs.customerId,
                String.format("Started drying at %s (%.1fs)", machine, durationMs / 1000.0));

        long elapsed;
        while ((elapsed = clock.now() - start) < durationMs) {
            machine.setProgress((int) (elapsed * 100 / durationMs));
            clock.sleep(50);
        }
        machine.setProgress(100);
        cs.dryEndTime = clock.now();
        SimLogger.log(Level.SUCCESS, cs.customerId, "Drying completed at " + machine);
    }

    public void release(Machine machine, boolean completed) {
        stats.dryerReleased();
        pool.release(machine, completed);
    }

    public Machine[] getMachines() { return pool.getMachines(); }
    public WaitQueue getQueue()    { return pool.getQueue(); }
}
