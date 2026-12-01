package com.assignment.laundry.gui;

import com.assignment.laundry.util.SimEvent;
import com.assignment.laundry.util.SimLogger;

import java.util.ArrayList;
import java.util.List;

/**
 * GUI-side copy of the event history. Only touched on the Event Dispatch Thread:
 * a Swing timer drains the thread-safe SimLogger queue into it in batches and notifies the log views.
 */
public class EventStore {

    public interface Listener {
        void onEvents(List<SimEvent> batch);
        void onCleared();
    }

    private final List<SimEvent> all = new ArrayList<>();
    private final List<Listener> listeners = new ArrayList<>();

    public void addListener(Listener l) { listeners.add(l); }
    public List<SimEvent> all()         { return all; }

    /** Pulls pending events from the simulation threads. Returns how many arrived. */
    public int drain() {
        List<SimEvent> batch = new ArrayList<>();
        SimLogger.drain(batch, 400);
        if (batch.isEmpty()) return 0;
        all.addAll(batch);
        for (Listener l : listeners) l.onEvents(batch);
        return batch.size();
    }

    public void clear() {
        all.clear();
        SimLogger.clear();
        for (Listener l : listeners) l.onCleared();
    }
}
