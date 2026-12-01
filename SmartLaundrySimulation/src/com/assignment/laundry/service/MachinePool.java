package com.assignment.laundry.service;

import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.Machine;
import com.assignment.laundry.model.MachineState;
import com.assignment.laundry.model.WaitQueue;
import com.assignment.laundry.util.SimClock;

import java.util.concurrent.Semaphore;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A pool of identical machines shared by many customer threads (used for washers and dryers).
 *
 * Two different problems are solved by two different tools:
 *  - HOW MANY customers may be inside at once  -> a fair Semaphore (counting permits).
 *  - WHICH machine a customer gets             -> a ReentrantLock around the scan of the
 *    machine array, so two threads can never claim the same machine.
 */
public class MachinePool {

    private final Machine[]     machines;
    private final Semaphore     permits;
    private final ReentrantLock lock = new ReentrantLock();
    private final WaitQueue     queue;
    private final SimClock      clock;

    public MachinePool(Machine.Type type, int count, String queueName, SimClock clock) {
        this.clock    = clock;
        this.machines = new Machine[count];
        for (int i = 0; i < count; i++) machines[i] = new Machine(i + 1, type);
        // fair = true: customers are served in arrival order, so nobody starves in the queue.
        // One permit per machine: at most `count` customers can hold a machine simultaneously.
        this.permits = new Semaphore(count, true);
        this.queue   = new WaitQueue(queueName);
    }

    /** Blocks until a machine is free and claims it. The customer is visible in the queue while waiting. */
    public Machine acquire(CustomerStats cs) throws InterruptedException {
        queue.enter(cs.customerId, clock.now());
        try {
            permits.acquire();               // blocks here while every machine is busy
        } finally {
            queue.leave(cs.customerId);      // also runs if the thread is interrupted while waiting
        }
        lock.lock();                         // critical section: pick exactly one AVAILABLE machine
        try {
            for (Machine m : machines) {
                if (m.getState() == MachineState.AVAILABLE) {
                    m.claim(cs.customerId, clock.now());
                    return m;
                }
            }
        } finally {
            lock.unlock();
        }
        permits.release();                   // cannot happen (permits <= available machines) but never leak a permit
        throw new IllegalStateException("Permit granted but no machine available in " + queue.name());
    }

    /** Returns the machine to the pool. Always call from a finally block. */
    public void release(Machine machine, boolean completed) {
        lock.lock();
        try {
            machine.release(clock.now(), completed);   // state must be AVAILABLE *before* the permit is returned
        } finally {
            lock.unlock();
        }
        permits.release();
    }

    /** Demo helper: asks one machine that is currently working to fail. */
    public boolean injectFailure() {
        lock.lock();
        try {
            for (Machine m : machines) if (m.requestForcedFailure()) return true;
            return false;
        } finally {
            lock.unlock();
        }
    }

    public Machine[]  getMachines() { return machines; }
    public WaitQueue  getQueue()    { return queue; }
    public int        permitsInUse() { return machines.length - permits.availablePermits(); }
}
