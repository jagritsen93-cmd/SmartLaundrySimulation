package com.assignment.laundry.gui;

import com.assignment.laundry.config.SimulationConfig;
import com.assignment.laundry.gui.AppModel.*;
import com.assignment.laundry.gui.Controls.*;
import com.assignment.laundry.simulation.LaundrySimulation;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Simulation settings. The Normal and Congested scenarios always run with the figures required by the
 * assignment, so those values are shown locked. Only the Custom scenario can change them, and every value
 * is clamped by SimulationConfig.validate() so a setting can never break the required scenario.
 */
public class SettingsPage extends JPanel implements SimPage {

    private final Actions actions;

    // indices into the stepper array
    private static final int CUST = 0, WASH = 1, DRY = 2, KIOSK = 3, ARR_MIN = 4, ARR_MAX = 5, WMIN = 6, WMAX = 7,
            DMIN = 8, DMAX = 9, PMIN = 10, PMAX = 11, WFAIL = 12, PFAIL = 13, TARGET = 14, SPEED = 15, TRIG = 16, OWNER = 17;
    private final Stepper[] s = new Stepper[18];
    private final double[] defaults = {50, 6, 4, 2, 0, 3, 4, 6, 3, 5, 1, 2, 5, 5, 60, 1, 10, 5};
    private final double[] custom = defaults.clone();
    private final Toggle congestion = new Toggle("Enable congested scenario", "Both kiosks fail during the run", false);
    private final Toggle staggered  = new Toggle("Staggered arrivals", "Off: each arrives after its own 0-3s", false);
    private final Stepper threshold = new Stepper("Owner called at", "customers", 30, 30, 1, 0, 30, "Fixed by the assignment");

    private Mode mode = Mode.NORMAL;
    private boolean running;
    private final Banner banner = new Banner();

    public SettingsPage(Actions actions) {
        this.actions = actions;
        setOpaque(false);
        setLayout(new BorderLayout());

        s[CUST]  = new Stepper("Customers", "", 1, 99, 1, 0, 50, "One thread per customer");
        s[WASH]  = new Stepper("Washers", "", 1, 12, 1, 0, 6, "Semaphore permits");
        s[DRY]   = new Stepper("Dryers", "", 1, 12, 1, 0, 4, "Semaphore permits");
        s[KIOSK] = new Stepper("Payment kiosks", "", 1, 6, 1, 0, 2, "Semaphore permits");
        s[ARR_MIN] = new Stepper("Arrival delay - min", "s", 0, 10, 0.5, 1, 0, "");
        s[ARR_MAX] = new Stepper("Arrival delay - max", "s", 0, 10, 0.5, 1, 3, "");
        s[WMIN] = new Stepper("Washing - min", "s", 0.5, 20, 0.5, 1, 4, "");
        s[WMAX] = new Stepper("Washing - max", "s", 0.5, 20, 0.5, 1, 6, "");
        s[DMIN] = new Stepper("Drying - min", "s", 0.5, 20, 0.5, 1, 3, "");
        s[DMAX] = new Stepper("Drying - max", "s", 0.5, 20, 0.5, 1, 5, "");
        s[PMIN] = new Stepper("Payment - min", "s", 0.5, 10, 0.5, 1, 1, "");
        s[PMAX] = new Stepper("Payment - max", "s", 0.5, 10, 0.5, 1, 2, "");
        s[WFAIL] = new Stepper("Washer failure probability", "%", 0, 50, 1, 0, 5, "Per wash cycle");
        s[PFAIL] = new Stepper("Payment failure probability", "%", 0, 50, 1, 0, 5, "Per payment");
        s[TARGET] = new Stepper("Target duration", "s", 10, 600, 5, 0, 60, "Shown as 00:37 / 01:00 in the header");
        s[SPEED]  = new Stepper("Playback speed", "x", 1, 8, 1, 0, 1, "1 = real time");
        s[TRIG]   = new Stepper("Kiosks fail at", "s", 2, 20, 1, 0, 10, "Seconds after start");
        s[OWNER]  = new Stepper("Owner repair time", "s", 1, 15, 1, 0, 5, "Time to fix both kiosks");

        Ui.ScrollablePanel content = new Ui.ScrollablePanel(null);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));
        content.add(StatisticsPage.pageTitle("Settings", "Applied the next time you press START"));
        content.add(Box.createVerticalStrut(10));
        content.add(banner);
        content.add(Box.createVerticalStrut(12));

        JPanel cols = new Ui.FixedHeightPanel(new Ui.WrapColumns(380, 14));
        JPanel c1 = column(), c2 = column(), c3 = column();
        c1.add(card("FACILITY", Theme.BLUE, s[CUST], s[WASH], s[DRY], s[KIOSK]));
        c1.add(Box.createVerticalStrut(14));
        c1.add(card("RUN", Theme.TEAL, s[TARGET], s[SPEED], staggered));
        c2.add(card("TIMINGS (SECONDS)", Theme.ORANGE, s[ARR_MIN], s[ARR_MAX], s[WMIN], s[WMAX], s[DMIN], s[DMAX], s[PMIN], s[PMAX]));
        c3.add(card("FAILURES", Theme.RED, s[WFAIL], s[PFAIL]));
        c3.add(Box.createVerticalStrut(14));
        c3.add(card("CONGESTION SCENARIO", Theme.PURPLE, congestion, s[TRIG], threshold, s[OWNER]));
        cols.add(c1); cols.add(c2); cols.add(c3);
        content.add(cols);
        content.add(Box.createVerticalStrut(14));

        JPanel btns = new Ui.FixedHeightPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        PillButton apply = new PillButton("APPLY & RESET", Icons.Kind.CHECK, Theme.BLUE);
        PillButton defs  = new PillButton("RESTORE ASSIGNMENT VALUES", Icons.Kind.RESET, Theme.NAVY_600);
        apply.setPreferredSize(new Dimension(170, 40));
        defs.setPreferredSize(new Dimension(250, 40));
        defs.outline(true);
        apply.addActionListener(e -> { if (!running) actions.reset(); });
        defs.addActionListener(e -> { if (mode == Mode.CUSTOM && !running) { load(defaults); congestion.setOn(false); staggered.setOn(false); } });
        btns.add(apply); btns.add(defs);
        content.add(btns);

        add(Ui.scroll(content), BorderLayout.CENTER);
        onMode(Mode.NORMAL, false);
    }

    private static JPanel column() {
        JPanel p = new JPanel(); p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        return p;
    }

    private static Card card(String title, Color accent, JComponent... rows) {
        Card c = new Card(title, accent);
        JPanel p = new JPanel(); p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        for (JComponent r : rows) { r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); p.add(r); p.add(Box.createVerticalStrut(4)); }
        c.body().add(p);
        return c;
    }

    // ── values <-> config ───────────────────────────────────────────────
    private void load(double[] v) { for (int i = 0; i < s.length; i++) s[i].setValue(v[i]); }
    private void save(double[] v) { for (int i = 0; i < s.length; i++) v[i] = s[i].value(); }

    public double speed() { return s[SPEED].value(); }
    public boolean congestionEnabled() { return congestion.isOn(); }

    /** Copies the custom values into SimulationConfig (called only for the Custom scenario). */
    public void writeCustomToConfig() {
        SimulationConfig.NUM_CUSTOMERS = (int) s[CUST].value();
        SimulationConfig.NUM_WASHERS = (int) s[WASH].value();
        SimulationConfig.NUM_DRYERS = (int) s[DRY].value();
        SimulationConfig.NUM_PAYMENT_KIOSKS = (int) s[KIOSK].value();
        SimulationConfig.ARRIVAL_MIN_MS = ms(s[ARR_MIN]);  SimulationConfig.ARRIVAL_MAX_MS = ms(s[ARR_MAX]);
        SimulationConfig.WASH_MIN_MS = ms(s[WMIN]);        SimulationConfig.WASH_MAX_MS = ms(s[WMAX]);
        SimulationConfig.DRY_MIN_MS = ms(s[DMIN]);         SimulationConfig.DRY_MAX_MS = ms(s[DMAX]);
        SimulationConfig.PAYMENT_MIN_MS = ms(s[PMIN]);     SimulationConfig.PAYMENT_MAX_MS = ms(s[PMAX]);
        SimulationConfig.WASHER_FAIL_PROB = s[WFAIL].value() / 100.0;
        SimulationConfig.PAYMENT_FAIL_PROB = s[PFAIL].value() / 100.0;
        SimulationConfig.TARGET_DURATION_SEC = (int) s[TARGET].value();
        SimulationConfig.CONGESTION_TRIGGER_MS = ms(s[TRIG]);
        SimulationConfig.OWNER_REPAIR_MS = ms(s[OWNER]);
        SimulationConfig.ARRIVAL_STAGGERED = staggered.isOn();
    }
    private static int ms(Stepper st) { return (int) Math.round(st.value() * 1000); }

    /** The scenario changed: show the right values and lock/unlock the fields. */
    public void onMode(Mode m, boolean isRunning) {
        if (mode == Mode.CUSTOM && m != Mode.CUSTOM) save(custom);          // remember what the user typed
        double sp = s[SPEED].value();
        if (m != mode || !banner.initialised) {
            if (m == Mode.CUSTOM) load(custom); else load(defaults);
            if (m != Mode.CUSTOM) { congestion.setOn(m == Mode.CONGESTED); staggered.setOn(false); }
            s[SPEED].setValue(sp);                                           // playback speed is not part of the assignment
        }
        mode = m; running = isRunning;
        banner.initialised = true;
        applyLocks();
    }

    private void applyLocks() {
        boolean edit = mode == Mode.CUSTOM && !running;
        for (int i = 0; i < s.length; i++) s[i].setLocked(!edit);
        s[SPEED].setLocked(running);
        congestion.setLocked(!edit); staggered.setLocked(!edit);
        threshold.setLocked(true);
        banner.setMode(mode);
    }

    @Override public void bind(LaundrySimulation sim) { }

    @Override public void refresh(LaundrySimulation sim) {
        boolean r = sim.isRunning();
        if (r != running) { running = r; applyLocks(); }
    }

    // ── banner ──────────────────────────────────────────────────────────
    private final class Banner extends JPanel {
        boolean initialised;
        private Mode m = Mode.NORMAL;
        private final PillButton edit = new PillButton("Edit in Custom Simulation", Icons.Kind.SETTINGS, Theme.BLUE);

        Banner() {
            setOpaque(false);
            setLayout(new FlowLayout(FlowLayout.RIGHT, 16, 16));
            edit.setPreferredSize(new Dimension(220, 36));
            edit.addActionListener(e -> actions.selectMode(Mode.CUSTOM));
            add(edit);
            setPreferredSize(new Dimension(100, 68));
        }
        void setMode(Mode m) { this.m = m; edit.setVisible(m != Mode.CUSTOM); repaint(); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 68); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth() - 3, h = getHeight() - 4;
            boolean cu = m == Mode.CUSTOM;
            Color c = cu ? Theme.PURPLE : m == Mode.CONGESTED ? Theme.RED : Theme.BLUE;
            g2.setColor(Theme.alpha(c, 18)); g2.fill(new RoundRectangle2D.Float(0, 0, w, h, 16, 16));
            g2.setColor(Theme.alpha(c, 90)); g2.draw(new RoundRectangle2D.Float(0, 0, w, h, 16, 16));
            Icons.paint(g2, cu ? Icons.Kind.SETTINGS : Icons.Kind.LOCK, 18, (h - 24) / 2f, 24, c);
            String title, sub;
            if (running) { title = "Simulation running"; sub = "Settings are locked until the run is stopped or reset."; }
            else if (cu) { title = "CUSTOM SIMULATION"; sub = "Edit the values, then press START. Values are clamped to safe ranges and the owner threshold (30) is fixed. A congested custom run uses at least 35 customers."; }
            else if (m == Mode.CONGESTED) { title = "CONGESTED SCENARIO - assignment values locked"; sub = "50 customers, 6 washers, 4 dryers, 2 kiosks, 5% failures. Both kiosks fail at 00:10 and the owner is called at 30 waiting customers."; }
            else { title = "NORMAL SIMULATION - assignment values locked"; sub = "50 customers, 6 washers, 4 dryers, 2 kiosks, arrivals 0-3s, washing 4-6s, drying 3-5s, payment 1-2s, 5% failures."; }
            Theme.text(g2, title, 54, 27, Theme.font(Font.BOLD, 13.5f), Theme.TXT);
            int maxW = w - 54 - (edit.isVisible() ? 250 : 20);
            Theme.text(g2, Theme.fit(g2, Theme.font(Font.PLAIN, 11.5f), sub, maxW), 54, 46, Theme.font(Font.PLAIN, 11.5f), Theme.TXT_SEC);
            g2.dispose();
        }
    }
}
