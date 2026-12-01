package com.assignment.laundry;

import com.assignment.laundry.config.SimulationConfig;
import com.assignment.laundry.gui.MainDashboard;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.util.SimLogger;

import javax.swing.*;

public class Main {

    /**
     * Usage:
     *   (no args)                       open the dashboard
     *   --headless [--congested] [--speed=4]   run without GUI, print the log to the console
     */
    public static void main(String[] args) {
        boolean headless = false, congested = false;
        for (String a : args) {
            if (a.equalsIgnoreCase("--headless"))  headless = true;
            if (a.equalsIgnoreCase("--congested")) congested = true;
            if (a.toLowerCase().startsWith("--speed=")) SimulationConfig.SPEED = Double.parseDouble(a.substring(8));
        }

        if (headless) {
            runHeadless(congested);
        } else {
            // Swing components must be created on the Event Dispatch Thread.
            SwingUtilities.invokeLater(MainDashboard::new);
        }
    }

    /** Run without GUI – useful for testing and for a console-only demonstration. */
    private static void runHeadless(boolean congested) {
        SimLogger.log("Running in headless mode (no GUI)");
        LaundrySimulation sim = new LaundrySimulation();
        sim.setCongestionEnabled(congested);
        sim.start();
        try {
            if (!sim.awaitCompletion(10 * 60_000L)) System.out.println("Timed out waiting for the simulation");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
