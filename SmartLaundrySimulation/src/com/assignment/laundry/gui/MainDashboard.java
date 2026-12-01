package com.assignment.laundry.gui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/** The application window. All behaviour lives in {@link AppShell}. */
public class MainDashboard extends JFrame {

    public MainDashboard() {
        super("Smart Laundry Facility — Concurrent Simulation System");
        AppShell shell = new AppShell();
        setContentPane(shell);

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                shell.shutdown();                       // interrupt every customer thread before exiting
                dispose();
                System.exit(0);
            }
        });

        Dimension scr = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1780, scr.width - 40), Math.min(1010, scr.height - 50));
        setMinimumSize(new Dimension(1100, 680));
        setLocationRelativeTo(null);
        setVisible(true);
    }
}
