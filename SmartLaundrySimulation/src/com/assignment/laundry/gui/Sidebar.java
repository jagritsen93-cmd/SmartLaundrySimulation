package com.assignment.laundry.gui;

import com.assignment.laundry.gui.AppModel.Actions;
import com.assignment.laundry.gui.AppModel.Mode;
import com.assignment.laundry.gui.AppModel.Page;
import com.assignment.laundry.simulation.LaundrySimulation.State;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** Left sidebar: scenario + page navigation, the four simulation controls, and the demo tools. */
public class Sidebar extends Ui.ScrollablePanel {

    private final Actions actions;
    private final Nav nav = new Nav();
    private final StateBanner banner = new StateBanner();
    private final PillButton start  = new PillButton("START SIMULATION", Icons.Kind.PLAY, Theme.GREEN);
    private final PillButton pause  = new PillButton("PAUSE", Icons.Kind.PAUSE, new Color(0xD97706));
    private final PillButton stop   = new PillButton("STOP", Icons.Kind.STOP, Theme.RED);
    private final PillButton reset  = new PillButton("RESET", Icons.Kind.RESET, new Color(0x64748B));
    private final PillButton injW   = new PillButton("Washer failure", Icons.Kind.BOLT, new Color(0xFB923C));
    private final PillButton injP   = new PillButton("Payment failure", Icons.Kind.BOLT, new Color(0xA78BFA));
    private final PillButton outage = new PillButton("Kiosk outage", Icons.Kind.WARNING, new Color(0xF87171));
    private final HintLabel hint = new HintLabel();

    public Sidebar(Actions actions) {
        super(null);
        this.actions = actions;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(14, 12, 14, 12));

        add(nav);
        add(Box.createVerticalStrut(10));
        add(sectionLabel("SIMULATION CONTROLS"));
        add(Box.createVerticalStrut(6));

        start.setPreferredSize(new Dimension(100, 42));
        JPanel top = new JPanel(new GridLayout(1, 1)); top.setOpaque(false); top.add(start);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        add(top);
        add(Box.createVerticalStrut(6));
        JPanel row = new JPanel(new GridLayout(1, 3, 6, 0)); row.setOpaque(false);
        for (PillButton b : new PillButton[]{pause, stop, reset}) { b.setPreferredSize(new Dimension(60, 36)); b.setFont(Theme.font(Font.BOLD, 10.5f)); row.add(b); }
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        add(row);
        add(Box.createVerticalStrut(8));
        banner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        add(banner);
        add(Box.createVerticalStrut(14));

        add(sectionLabel("DEMO TOOLS"));
        add(Box.createVerticalStrut(6));
        for (PillButton b : new PillButton[]{injW, injP, outage}) {
            b.outline(true).radius(10);
            b.setPreferredSize(new Dimension(100, 32)); b.setFont(Theme.font(Font.BOLD, 11f));
            JPanel p = new JPanel(new GridLayout(1, 1)); p.setOpaque(false); p.add(b);
            p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
            add(p); add(Box.createVerticalStrut(5));
        }
        hint.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        add(hint);
        add(Box.createVerticalGlue());

        start.addActionListener(e -> actions.start());
        pause.addActionListener(e -> actions.pauseResume());
        stop.addActionListener(e -> actions.stop());
        reset.addActionListener(e -> actions.reset());
        injW.addActionListener(e -> hint.show(actions.injectWasherFailure()));
        injP.addActionListener(e -> hint.show(actions.injectPaymentFailure()));
        outage.addActionListener(e -> hint.show(actions.triggerKioskOutage()));
        setState(State.IDLE, Mode.NORMAL, Page.DASHBOARD);
    }

    private JComponent sectionLabel(String t) {
        JComponent c = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = Theme.quality(g);
                Theme.text(g2, t, 6, 12, Theme.font(Font.BOLD, 10f), new Color(0x6F82AB));
                g2.dispose();
            }
        };
        c.setPreferredSize(new Dimension(100, 18)); c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        return c;
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.quality(g);
        g2.setPaint(new GradientPaint(0, 0, Theme.NAVY_900, 0, getHeight(), Theme.NAVY_950));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.setColor(Theme.NAVY_700); g2.fillRect(getWidth() - 1, 0, 1, getHeight());
        g2.dispose();
    }

    /** Enables/disables controls according to the simulation state (START off while running, etc). */
    public void setState(State s, Mode mode, Page page) {
        boolean running = s == State.RUNNING, paused = s == State.PAUSED, live = running || paused;
        start.setEnabled(!live);
        pause.setEnabled(live);
        pause.setText(paused ? "RESUME" : "PAUSE");
        stop.setEnabled(live);
        reset.setEnabled(s != State.IDLE);
        injW.setEnabled(running); injP.setEnabled(running); outage.setEnabled(running);
        banner.set(s);
        nav.set(mode, page);
    }

    // ── navigation list ─────────────────────────────────────────────────
    private final class Nav extends JComponent {
        private record Item(String label, Icons.Kind icon, Mode mode, Page page) {}
        private final Object[] layout = {
                "SCENARIO",
                new Item("Normal Simulation",  Icons.Kind.PLAY,      Mode.NORMAL,    null),
                new Item("Congested Scenario", Icons.Kind.WARNING,   Mode.CONGESTED, null),
                new Item("Custom Simulation",  Icons.Kind.SETTINGS,  Mode.CUSTOM,    null),
                "OVERVIEW",
                new Item("Dashboard",     Icons.Kind.DASHBOARD, null, Page.DASHBOARD),
                new Item("Statistics",    Icons.Kind.CHART,     null, Page.STATISTICS),
                new Item("Event Log",     Icons.Kind.LOG,       null, Page.EVENTLOG),
                new Item("Customer List", Icons.Kind.USERS,     null, Page.CUSTOMERS),
                "SYSTEM",
                new Item("Settings", Icons.Kind.SETTINGS, null, Page.SETTINGS),
                new Item("About",    Icons.Kind.INFO,     null, Page.ABOUT),
        };
        private Mode mode = Mode.NORMAL; private Page page = Page.DASHBOARD;
        private int hover = -1;
        private static final int ROW = 38, HEAD = 26;

        Nav() {
            int h = 0; for (Object o : layout) h += o instanceof String ? HEAD : ROW;
            setPreferredSize(new Dimension(100, h)); setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
            MouseAdapter m = new MouseAdapter() {
                @Override public void mouseMoved(MouseEvent e) { int i = at(e.getY()); if (i != hover) { hover = i; setCursor(Cursor.getPredefinedCursor(i >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR)); repaint(); } }
                @Override public void mouseExited(MouseEvent e) { hover = -1; repaint(); }
                @Override public void mouseClicked(MouseEvent e) {
                    int i = at(e.getY());
                    if (i < 0) return;
                    Item it = (Item) layout[i];
                    if (it.mode != null) actions.selectMode(it.mode); else actions.navigate(it.page);
                }
            };
            addMouseListener(m); addMouseMotionListener(m);
        }
        void set(Mode m, Page p) { if (m != mode || p != page) { mode = m; page = p; repaint(); } }

        private int at(int y) {
            int cy = 0;
            for (int i = 0; i < layout.length; i++) {
                int h = layout[i] instanceof String ? HEAD : ROW;
                if (y >= cy && y < cy + h) return layout[i] instanceof Item ? i : -1;
                cy += h;
            }
            return -1;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth(), y = 0;
            for (int i = 0; i < layout.length; i++) {
                if (layout[i] instanceof String s) {
                    Theme.text(g2, s, 6, y + 17, Theme.font(Font.BOLD, 10f), new Color(0x6F82AB));
                    y += HEAD; continue;
                }
                Item it = (Item) layout[i];
                boolean pageSel = it.page != null && it.page == page;
                boolean modeSel = it.mode != null && it.mode == mode;
                boolean hov = i == hover;
                RoundRectangle2D r = new RoundRectangle2D.Float(0, y + 2, w, ROW - 4, 12, 12);
                if (pageSel) {
                    g2.setPaint(new GradientPaint(0, 0, new Color(0x2563EB), w, 0, new Color(0x1D4ED8)));
                    g2.fill(r);
                } else if (hov) { g2.setColor(new Color(255, 255, 255, 16)); g2.fill(r); }
                else if (modeSel) { g2.setColor(new Color(255, 255, 255, 10)); g2.fill(r); }
                Color ic = pageSel ? Color.WHITE : modeSel ? scenarioColor(it.mode) : (hov ? Theme.ON_DARK : Theme.ON_DARK_MUTED);
                Icons.paint(g2, it.icon, 14, y + (ROW - 18) / 2f, 18, ic);
                Theme.text(g2, it.label, 44, y + 24, Theme.font(modeSel || pageSel ? Font.BOLD : Font.PLAIN, 12.5f),
                        pageSel ? Color.WHITE : modeSel ? Theme.ON_DARK : (hov ? Theme.ON_DARK : new Color(0xB4C0DB)));
                if (it.mode != null) {                      // radio indicator for the selected scenario
                    float cx = w - 20, cy = y + ROW / 2f;
                    g2.setColor(modeSel ? scenarioColor(it.mode) : new Color(255, 255, 255, 60));
                    g2.setStroke(new BasicStroke(1.6f));
                    g2.draw(new java.awt.geom.Ellipse2D.Float(cx - 6, cy - 6, 12, 12));
                    if (modeSel) g2.fill(new java.awt.geom.Ellipse2D.Float(cx - 3, cy - 3, 6, 6));
                }
                y += ROW;
            }
            g2.dispose();
        }
        private Color scenarioColor(Mode m) { return m == Mode.CONGESTED ? new Color(0xF87171) : m == Mode.CUSTOM ? new Color(0xC4B5FD) : new Color(0x4ADE80); }
    }

    // ── state banner ("SIMULATION PAUSED", "SIMULATION STOPPED"...) ─────
    private static final class StateBanner extends JComponent {
        private State s = State.IDLE;
        StateBanner() { setPreferredSize(new Dimension(100, 34)); }
        void set(State s) { if (s != this.s) { this.s = s; repaint(); } }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            String t; Color c; Icons.Kind k;
            switch (s) {
                case RUNNING   -> { t = "SIMULATION RUNNING";   c = new Color(0x4ADE80); k = Icons.Kind.PLAY; }
                case PAUSED    -> { t = "SIMULATION PAUSED";    c = new Color(0xFBBF24); k = Icons.Kind.PAUSE; }
                case STOPPED   -> { t = "SIMULATION STOPPED";   c = new Color(0xF87171); k = Icons.Kind.STOP; }
                case COMPLETED -> { t = "SIMULATION COMPLETE";  c = new Color(0x34D399); k = Icons.Kind.CHECK; }
                default        -> { t = "READY TO START";       c = new Color(0x94A3B8); k = Icons.Kind.CLOCK; }
            }
            float a = s == State.PAUSED ? 0.6f + 0.4f * Theme.pulse(1.0) : 1f;
            g2.setColor(Theme.alpha(c, 28)); g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
            g2.setColor(Theme.alpha(c, 90)); g2.draw(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
            Icons.paint(g2, k, 11, (getHeight() - 14) / 2f, 14, Theme.alpha(c, (int) (255 * a)));
            Theme.text(g2, t, 33, getHeight() / 2f + 4, Theme.font(Font.BOLD, 11f), Theme.alpha(c, (int) (255 * a)));
            g2.dispose();
        }
    }

    private static final class HintLabel extends JComponent {
        private String text = ""; private long until;
        HintLabel() { setPreferredSize(new Dimension(100, 30)); }
        void show(String t) { text = t == null ? "" : t; until = System.currentTimeMillis() + 4500; repaint(); }
        @Override protected void paintComponent(Graphics g) {
            if (System.currentTimeMillis() > until || text.isEmpty()) {
                if (!text.isEmpty()) { text = ""; }
                return;
            }
            Graphics2D g2 = Theme.quality(g);
            Font f = Theme.font(Font.PLAIN, 10.5f);
            Theme.text(g2, Theme.fit(g2, f, text, getWidth() - 10), 6, 14, f, new Color(0xA5B4FC));
            g2.dispose();
        }
        void tick() { if (!text.isEmpty() && System.currentTimeMillis() > until) repaint(); }
    }

    public void tick() { hint.tick(); banner.repaint(); }
}
