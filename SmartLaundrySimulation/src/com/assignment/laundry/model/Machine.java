package com.assignment.laundry.model;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A washer, dryer or payment kiosk.
 *
 * All displayed state lives in ONE immutable {@link Snapshot} that is swapped atomically.
 * The GUI reads it with a single volatile read, so it can never see a half-updated machine
 * (e.g. state BUSY with the previous customer's id). Writers are already serialised by the
 * owning service's ReentrantLock; the AtomicReference only makes the hand-off to the
 * Event Dispatch Thread safe without any locking on the GUI side.
 */
public class Machine {

    public enum Type { WASHER, DRYER, PAYMENT }

    /** Immutable view of a machine at one instant. Times are simulation milliseconds. */
    public record Snapshot(MachineState state, int occupantId, long phaseStartMs, long phaseDurationMs,
                           int progress, String note, int lastDoneCustomer, long lastDoneAtMs) {

        Snapshot with(MachineState s, int occ, long start, long dur, int prog, String n) {
            return new Snapshot(s, occ, start, dur, prog, n, lastDoneCustomer, lastDoneAtMs);
        }

        /** 0.0 - 1.0 progress of the current phase, computed from the simulation clock. */
        public double fraction(long nowMs) {
            if (phaseDurationMs <= 0) return 0;
            return Math.max(0, Math.min(1, (nowMs - phaseStartMs) / (double) phaseDurationMs));
        }

        public long elapsedMs(long nowMs)   { return Math.max(0, Math.min(phaseDurationMs, nowMs - phaseStartMs)); }
        public long remainingMs(long nowMs) { return Math.max(0, phaseDurationMs - (nowMs - phaseStartMs)); }
    }

    private final int  id;
    private final Type type;
    private final AtomicReference<Snapshot> snap =
            new AtomicReference<>(new Snapshot(MachineState.AVAILABLE, -1, 0, 0, 0, "", -1, Long.MIN_VALUE / 2));

    /** Total time spent BUSY, used for the utilisation chart. */
    private final AtomicLong busyMs = new AtomicLong();
    /** Set by the demo "inject failure" button; consumed by the thread operating the machine. */
    private final AtomicBoolean forcedFailure = new AtomicBoolean();

    public Machine(int id, Type type) {
        this.id   = id;
        this.type = type;
    }

    public int          getId()         { return id; }
    public Type         getType()       { return type; }
    public Snapshot     snapshot()      { return snap.get(); }
    public MachineState getState()      { return snap.get().state(); }
    public int          getProgress()   { return snap.get().progress(); }
    public int          getOccupantId() { return snap.get().occupantId(); }

    // ── Transitions (called by the service that owns this machine) ──────
    public void claim(int customerId, long now) {
        forcedFailure.set(false);
        snap.updateAndGet(s -> s.with(MachineState.BUSY, customerId, now, 0, 0, ""));
    }

    public void beginCycle(long now, long durationMs) {
        snap.updateAndGet(s -> s.with(MachineState.BUSY, s.occupantId(), now, durationMs, 0, ""));
    }

    public void setProgress(int p) {
        int v = Math.max(0, Math.min(100, p));
        snap.updateAndGet(s -> s.with(s.state(), s.occupantId(), s.phaseStartMs(), s.phaseDurationMs(), v, s.note()));
    }

    /** Breakdown / payment failure: shows a countdown of {@code countdownMs}. */
    public void fail(long now, long countdownMs, String note) {
        leave(snap.getAndUpdate(s -> s.with(MachineState.FAILED, s.occupantId(), now, countdownMs, s.progress(), note)), now);
    }

    public void retrying(long now, long countdownMs, String note) {
        snap.updateAndGet(s -> s.with(MachineState.RETRYING, s.occupantId(), now, countdownMs, s.progress(), note));
    }

    public void offline(long now, String note) {
        leave(snap.getAndUpdate(s -> s.with(MachineState.OFFLINE, -1, now, 0, 0, note)), now);
    }

    /** Back to AVAILABLE. {@code completed} remembers who just finished (for the COMPLETED flash). */
    public void release(long now, boolean completed) { release(now, completed, false); }

    /** As above, but the machine goes straight to OFFLINE (kiosk outage) instead of AVAILABLE. */
    public void release(long now, boolean completed, boolean goOffline) {
        Snapshot old = snap.getAndUpdate(s -> new Snapshot(
                goOffline ? MachineState.OFFLINE : MachineState.AVAILABLE, -1, now, 0, 0,
                goOffline ? "OFFLINE" : "",
                completed ? s.occupantId() : s.lastDoneCustomer(),
                completed ? now : s.lastDoneAtMs()));
        leave(old, now);
    }

    private void leave(Snapshot old, long now) {
        if (old.state() == MachineState.BUSY) busyMs.addAndGet(Math.max(0, now - old.phaseStartMs()));
    }

    // ── Demo failure injection ──────────────────────────────────────────
    public boolean requestForcedFailure() {
        return getState() == MachineState.BUSY && forcedFailure.compareAndSet(false, true);
    }
    public boolean consumeForcedFailure() { return forcedFailure.compareAndSet(true, false); }

    // ── Utilisation ─────────────────────────────────────────────────────
    public long busyMs(long now) {
        Snapshot s = snap.get();
        return busyMs.get() + (s.state() == MachineState.BUSY ? Math.max(0, now - s.phaseStartMs()) : 0);
    }

    @Override
    public String toString() {
        String n = switch (type) { case WASHER -> "Washer"; case DRYER -> "Dryer"; case PAYMENT -> "Kiosk"; };
        return n + "-" + id;
    }
}
