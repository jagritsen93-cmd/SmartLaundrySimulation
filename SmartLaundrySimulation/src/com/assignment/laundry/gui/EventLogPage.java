package com.assignment.laundry.gui;

import com.assignment.laundry.gui.AppModel.SimPage;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.util.SimEvent;
import com.assignment.laundry.util.SimEvent.Level;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.io.File;
import java.io.PrintWriter;
import java.util.EnumSet;
import java.util.Set;

/** Full event log with level filters, text search and export. Every line names the thread that produced it. */
public class EventLogPage extends JPanel implements SimPage {

    private final EventStore store;
    private final EventLogPane pane;
    private final Card card = new Card("EVENT LOG", Theme.GREEN, true);
    private final Controls.SearchField search = new Controls.SearchField("Filter: C07, Washer-3, failure...", 360);
    private final Controls.Chip[] chips = new Controls.Chip[5];
    private static final Level[] LEVELS = Level.values();

    public EventLogPage(EventStore store) {
        this.store = store;
        this.pane = new EventLogPane(store, 6000, false);
        setOpaque(false);
        setLayout(new BorderLayout(0, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        JPanel top = new JPanel(); top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(StatisticsPage.pageTitle("Event Log", "Every action, with the thread that performed it"));
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6)); tools.setOpaque(false);
        tools.setAlignmentX(Component.LEFT_ALIGNMENT);
        Color[] cols = {Theme.GREEN, Theme.BLUE, Theme.YELLOW, new Color(0xEA7A0A), Theme.RED};
        String[] names = {"Success", "Info", "Waiting", "Warning", "Error"};
        // order of Level enum is INFO, SUCCESS, WAITING, WARNING, ERROR -> map chip index to level
        Level[] map = {Level.SUCCESS, Level.INFO, Level.WAITING, Level.WARNING, Level.ERROR};
        for (int i = 0; i < 5; i++) {
            chips[i] = new Controls.Chip(names[i], cols[i]);
            chips[i].setSelected(true);
            chips[i].addActionListener(e -> applyFilter(map));
            tools.add(chips[i]);
        }
        tools.add(search);
        PillButton export = new PillButton("Export", Icons.Kind.DOWNLOAD, Theme.NAVY_600);
        export.setPreferredSize(new Dimension(104, 34));
        export.addActionListener(e -> export());
        tools.add(export);
        top.add(tools);
        add(top, BorderLayout.NORTH);

        card.body().add(pane);
        add(card, BorderLayout.CENTER);

        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { applyFilter(map); }
            public void removeUpdate(DocumentEvent e) { applyFilter(map); }
            public void changedUpdate(DocumentEvent e) { applyFilter(map); }
        });
    }

    private void applyFilter(Level[] map) {
        Set<Level> on = EnumSet.noneOf(Level.class);
        for (int i = 0; i < chips.length; i++) if (chips[i].isSelected()) on.add(map[i]);
        pane.setFilter(on, search.getText());
    }

    private void export() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("laundry-event-log.txt"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try (PrintWriter w = new PrintWriter(fc.getSelectedFile(), "UTF-8")) {
            for (SimEvent e : store.all()) w.println(e.format());
            JOptionPane.showMessageDialog(this, "Saved " + store.all().size() + " events.");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not save: " + ex.getMessage(), "Export failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    @Override public void bind(LaundrySimulation sim) { pane.reload(); }

    @Override public void refresh(LaundrySimulation sim) {
        card.setMeta(store.all().size() + " events · " + pane.shownCount() + " shown", Theme.TERM_INFO);
    }
}
