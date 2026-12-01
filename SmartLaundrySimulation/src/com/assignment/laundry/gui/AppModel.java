package com.assignment.laundry.gui;

/** Small shared enums and the callback interface between the chrome (header/sidebar) and the main window. */
public final class AppModel {

    private AppModel() {}

    public enum Page { DASHBOARD, STATISTICS, CUSTOMERS, EVENTLOG, SETTINGS, ABOUT }

    public enum Mode {
        NORMAL("Normal Simulation", "NORMAL"),
        CONGESTED("Congested Scenario", "CONGESTED"),
        CUSTOM("Custom Simulation", "CUSTOM");
        public final String title, tag;
        Mode(String title, String tag) { this.title = title; this.tag = tag; }
    }

    /** Everything the user can do from the sidebar / header. Implemented by MainDashboard. */
    public interface Actions {
        void navigate(Page p);
        void selectMode(Mode m);
        void start();
        void pauseResume();
        void stop();
        void reset();
        String injectWasherFailure();
        String injectPaymentFailure();
        String triggerKioskOutage();
    }

    /** Interface implemented by every page so the main window can drive it. */
    public interface SimPage {
        /** A new simulation object was prepared (new machines, new customers). */
        void bind(com.assignment.laundry.simulation.LaundrySimulation sim);
        /** Called ~10x per second on the Event Dispatch Thread while the page is visible. */
        void refresh(com.assignment.laundry.simulation.LaundrySimulation sim);
    }
}
