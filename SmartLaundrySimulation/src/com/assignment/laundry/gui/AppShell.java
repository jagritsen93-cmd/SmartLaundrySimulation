package com.assignment.laundry.gui;

import com.assignment.laundry.config.SimulationConfig;
import com.assignment.laundry.gui.AppModel.*;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.simulation.LaundrySimulation.State;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.Map;

/**
 * Content of the Smart Laundry monitoring dashboard (Swing). {@link MainDashboard} puts it in a window.
 *
 * It owns the current {@link LaundrySimulation}, translates the sidebar/header actions into simulation calls,
 * and polls the running simulation ~10 times per second. The simulation threads never touch Swing: they only write
 * thread-safe state (machine snapshots, wait queues, counters, the SimLogger queue) that this class reads
 * on the Event Dispatch Thread.
 */
public class AppShell extends JPanel implements Actions {

    private LaundrySimulation sim;
    private Mode mode = Mode.NORMAL;
    private Page page = Page.DASHBOARD;

    private final EventStore store = new EventStore();
    private final AppHeader header;
    private final Sidebar sidebar;
    private final CardLayout cards = new CardLayout();
    private final JPanel pagePanel = new JPanel(cards);
    private final Map<Page, SimPage> views = new EnumMap<>(Page.class);

    private final DashboardPage dashboard;
    private final SettingsPage settings;

    public AppShell() {
        super(new BorderLayout());
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); } catch (Exception ignored) {}

        header   = new AppHeader(this);
        sidebar  = new Sidebar(this);
        settings = new SettingsPage(this);
        dashboard = new DashboardPage(store, () -> mode);

        views.put(Page.DASHBOARD,  dashboard);
        views.put(Page.STATISTICS, new StatisticsPage(store));
        views.put(Page.CUSTOMERS,  new CustomersPage(store));
        views.put(Page.EVENTLOG,   new EventLogPage(store));
        views.put(Page.SETTINGS,   settings);
        views.put(Page.ABOUT,      new AboutPage(store));

        pagePanel.setOpaque(false);
        for (Map.Entry<Page, SimPage> e : views.entrySet()) pagePanel.add((JComponent) e.getValue(), e.getKey().name());

        JScrollPane side = new JScrollPane(sidebar, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        side.setBorder(null);
        side.getViewport().setBackground(Theme.NAVY_900);
        side.setPreferredSize(new Dimension(254, 100));
        side.getVerticalScrollBar().setUI(new Ui.ThinScrollBarUI(true));
        side.getVerticalScrollBar().setPreferredSize(new Dimension(8, 8));

        JPanel body = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) { g.setColor(Theme.PAGE_BG); g.fillRect(0, 0, getWidth(), getHeight()); }
        };
        body.add(side, BorderLayout.WEST);
        body.add(pagePanel, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);

        prepareSimulation();
        navigate(Page.DASHBOARD);

        new javax.swing.Timer(100, e -> tick()).start();                 // data refresh (10 Hz)
        new javax.swing.Timer(33, e -> animate()).start();               // moving parts (30 Hz)
    }

    /** Stops the running simulation (called when the window closes). */
    public void shutdown() { if (sim != null) sim.stop(); }

    // ═════════════════════════════════════════════════════════════════════
    // Simulation lifecycle
    // ═════════════════════════════════════════════════════════════════════
    private boolean congestedRun() { return mode == Mode.CONGESTED || (mode == Mode.CUSTOM && settings.congestionEnabled()); }

    /** Creates a fresh, not-yet-started simulation using the settings of the selected scenario. */
    private void prepareSimulation() {
        if (sim != null) sim.reset();
        double speed = settings.speed();
        // Normal and Congested always use the figures required by the assignment; only Custom uses the settings page.
        if (mode == Mode.CUSTOM) settings.writeCustomToConfig(); else SimulationConfig.applyAssignmentDefaults();
        SimulationConfig.SPEED = speed;
        SimulationConfig.validate(congestedRun());

        sim = new LaundrySimulation();
        sim.setCongestionEnabled(congestedRun());
        store.clear();
        for (SimPage p : views.values()) p.bind(sim);
        settings.onMode(mode, false);
        tick();
    }

    @Override public void start() {
        prepareSimulation();                   // always begin from a clean state
        sim.start();
        tick();
    }

    @Override public void pauseResume() {
        if (sim.isPaused()) sim.resume(); else sim.pause();
        tick();
    }

    @Override public void stop()  { sim.stop(); tick(); }
    @Override public void reset() { prepareSimulation(); }

    @Override public void selectMode(Mode m) {
        if (sim.isRunning()) return;           // a scenario cannot be switched in the middle of a run
        mode = m;
        prepareSimulation();
        navigate(m == Mode.CUSTOM ? Page.SETTINGS : Page.DASHBOARD);
    }

    @Override public void navigate(Page p) {
        page = p;
        cards.show(pagePanel, p.name());
        views.get(p).refresh(sim);
        tick();
    }

    @Override public String injectWasherFailure() {
        return sim.injectWasherFailure() ? "Washer failure injected." : "No washer is washing right now.";
    }
    @Override public String injectPaymentFailure() {
        return sim.injectPaymentFailure() ? "Payment failure injected." : "No payment is being processed right now.";
    }
    @Override public String triggerKioskOutage() {
        return sim.triggerKioskOutage() ? "Both kiosks are now OFFLINE." : "Kiosks are already offline.";
    }

    // ═════════════════════════════════════════════════════════════════════
    // Periodic refresh (Event Dispatch Thread)
    // ═════════════════════════════════════════════════════════════════════
    private void tick() {
        if (sim == null) return;
        store.drain();                                      // simulation threads -> log views
        State s = sim.getState();
        header.set(page, s, mode, sim.elapsedMs(), SimulationConfig.TARGET_DURATION_SEC);
        sidebar.setState(s, mode, page);
        views.get(page).refresh(sim);
        sidebar.tick();
    }

    private void animate() {
        if (page == Page.DASHBOARD) dashboard.animate();
        header.repaint(0, 0, header.getWidth(), header.getHeight());
        sidebar.repaint();
    }
}
