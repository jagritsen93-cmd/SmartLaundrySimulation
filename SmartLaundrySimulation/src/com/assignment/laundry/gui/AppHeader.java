package com.assignment.laundry.gui;

import com.assignment.laundry.gui.AppModel.Actions;
import com.assignment.laundry.gui.AppModel.Mode;
import com.assignment.laundry.gui.AppModel.Page;
import com.assignment.laundry.simulation.LaundrySimulation.State;
import com.assignment.laundry.util.SimClock;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** Top bar: brand, navigation tabs, running indicator and elapsed time. */
public class AppHeader extends JComponent {

    private static final Page[] TABS = {Page.DASHBOARD, Page.STATISTICS, Page.CUSTOMERS, Page.EVENTLOG, Page.SETTINGS};
    private static final String[] TAB_NAMES = {"Simulation", "Statistics", "Customers", "Event Log", "Settings"};

    private final Actions actions;
    private Page page = Page.DASHBOARD;
    private State state = State.IDLE;
    private Mode mode = Mode.NORMAL;
    private long elapsedMs;
    private int targetSec = 60;
    private final int[] tabX = new int[TABS.length], tabW = new int[TABS.length];
    private int hover = -1;

    public AppHeader(Actions actions) {
        this.actions = actions;
        setPreferredSize(new Dimension(1000, 66));
        setCursor(Cursor.getDefaultCursor());
        MouseAdapter m = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e)  { int h = tabAt(e.getX(), e.getY()); if (h != hover) { hover = h; setCursor(Cursor.getPredefinedCursor(h >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR)); repaint(); } }
            @Override public void mouseExited(MouseEvent e) { hover = -1; repaint(); }
            @Override public void mouseClicked(MouseEvent e) { int h = tabAt(e.getX(), e.getY()); if (h >= 0) actions.navigate(TABS[h]); }
        };
        addMouseListener(m); addMouseMotionListener(m);
    }

    private int tabAt(int x, int y) {
        if (y < 14 || y > 54) return -1;
        for (int i = 0; i < TABS.length; i++) if (x >= tabX[i] && x <= tabX[i] + tabW[i]) return i;
        return -1;
    }

    public void set(Page page, State state, Mode mode, long elapsedMs, int targetSec) {
        if (page == this.page && state == this.state && mode == this.mode && elapsedMs / 100 == this.elapsedMs / 100 && targetSec == this.targetSec && state != State.RUNNING) return;
        this.page = page; this.state = state; this.mode = mode; this.elapsedMs = elapsedMs; this.targetSec = targetSec;
        repaint();
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.quality(g);
        int w = getWidth(), h = getHeight();
        g2.setPaint(new GradientPaint(0, 0, Theme.NAVY_950, w, 0, Theme.NAVY_800));
        g2.fillRect(0, 0, w, h);
        g2.setColor(Theme.NAVY_700); g2.fillRect(0, h - 1, w, 1);

        // brand
        g2.setPaint(new GradientPaint(22, 13, new Color(0x3B82F6), 62, 53, new Color(0x1D4ED8)));
        g2.fill(new RoundRectangle2D.Float(22, 13, 40, 40, 12, 12));
        Icons.paint(g2, Icons.Kind.WASHER, 30, 21, 24, Color.WHITE);
        Theme.text(g2, "SMART LAUNDRY FACILITY", 74, 31, Theme.font(Font.BOLD, 15.5f), Theme.ON_DARK);
        Theme.text(g2, "Concurrent Simulation System", 74, 48, Theme.font(Font.PLAIN, 11f), Theme.ON_DARK_MUTED);

        // ── right side first, so the tabs can use whatever room is left ──
        String el = SimClock.mmss(elapsedMs) + " / " + SimClock.mmss(targetSec * 1000L);
        Font mf = Theme.mono(Font.BOLD, 17f);
        int ew = Theme.textWidth(g2, mf, el);
        int ex = w - 24 - ew;
        boolean over = elapsedMs > targetSec * 1000L;

        String full, shortL; Color c;
        switch (state) {
            case RUNNING   -> { full = "Simulation Running";   shortL = "Running";   c = new Color(0x22C55E); }
            case PAUSED    -> { full = "Simulation Paused";    shortL = "Paused";    c = new Color(0xFBBF24); }
            case STOPPED   -> { full = "Simulation Stopped";   shortL = "Stopped";   c = new Color(0xF87171); }
            case COMPLETED -> { full = "Simulation Completed"; shortL = "Completed"; c = new Color(0x34D399); }
            default        -> { full = "Ready";                shortL = "Ready";     c = new Color(0x94A3B8); }
        }
        Font pf = Theme.font(Font.BOLD, 12f), tf = Theme.font(Font.BOLD, 12.5f), cf = Theme.font(Font.BOLD, 10f);
        int cw = Theme.textWidth(g2, cf, mode.tag) + 18;
        int startX = 330;

        // pick the roomiest variant that fits: full label + chip, then smaller tab padding, then short label
        String label = full; int pad = 26; boolean chip = true, fitted = false;
        outer:
        for (String lab : new String[]{full, shortL}) {
            for (int p : new int[]{26, 18, 12, 8}) {
                int pw = Theme.textWidth(g2, pf, lab) + 46, px = ex - 30 - pw;
                int tabsEnd = startX;
                for (String t : TAB_NAMES) tabsEnd += Theme.textWidth(g2, tf, t) + p + 4;
                if (tabsEnd + cw + 24 <= px) { label = lab; pad = p; chip = true; fitted = true; break outer; }
                if (tabsEnd + 8 <= px)       { label = lab; pad = p; chip = false; fitted = true; break outer; }
            }
        }
        if (!fitted) { label = shortL; pad = 8; chip = false; }

        // tabs
        int x = startX;
        for (int i = 0; i < TABS.length; i++) {
            int tw = Theme.textWidth(g2, tf, TAB_NAMES[i]) + pad;
            tabX[i] = x; tabW[i] = tw;
            boolean active = TABS[i] == page, hov = i == hover;
            if (active) {
                g2.setColor(Theme.alpha(new Color(0x3B82F6), 46));
                g2.fill(new RoundRectangle2D.Float(x, 15, tw, 36, 12, 12));
                g2.setColor(new Color(0x60A5FA)); g2.fillRoundRect(x + Math.min(14, pad / 2), 48, tw - 2 * Math.min(14, pad / 2), 3, 3, 3);
            } else if (hov) {
                g2.setColor(new Color(255, 255, 255, 14)); g2.fill(new RoundRectangle2D.Float(x, 15, tw, 36, 12, 12));
            }
            Theme.textCentered(g2, TAB_NAMES[i], x + tw / 2f, 38, tf, active ? Color.WHITE : (hov ? Theme.ON_DARK : Theme.ON_DARK_MUTED));
            x += tw + 4;
        }

        // elapsed block
        Theme.text(g2, "Elapsed Time", ex, 24, Theme.font(Font.PLAIN, 10f), Theme.ON_DARK_MUTED);
        Theme.text(g2, el, ex, 45, mf, over ? new Color(0xFBBF24) : Theme.ON_DARK);
        Theme.bar(g2, ex, 52, ew, 3, Math.min(1.0, elapsedMs / (targetSec * 1000.0)), over ? new Color(0xFBBF24) : new Color(0x3B82F6), new Color(255, 255, 255, 30));

        // status pill
        int pw = Theme.textWidth(g2, pf, label) + 46, px = ex - 30 - pw;
        g2.setColor(Theme.alpha(c, 34)); g2.fill(new RoundRectangle2D.Float(px, 16, pw, 34, 34, 34));
        g2.setColor(Theme.alpha(c, 110)); g2.draw(new RoundRectangle2D.Float(px, 16, pw, 34, 34, 34));
        if (state == State.RUNNING) {           // pulsing halo = visible heartbeat of the running simulation
            float p = Theme.pulse(1.1);
            g2.setColor(Theme.alpha(c, (int) (90 * (1 - p)))); g2.fillOval(px + 10 - (int) (5 * p), 33 - 6 - (int) (5 * p), 12 + (int) (10 * p), 12 + (int) (10 * p));
        }
        g2.setColor(c); g2.fillOval(px + 14, 29, 8, 8);
        Theme.text(g2, label, px + 32, 38, pf, c);

        // mode chip (only when there is room; the mode is also shown in the sidebar)
        if (chip) {
            int cx2 = px - 12 - cw;
            Color mc = mode == Mode.CONGESTED ? new Color(0xF87171) : mode == Mode.CUSTOM ? new Color(0xC4B5FD) : new Color(0x7DD3FC);
            g2.setColor(Theme.alpha(mc, 30)); g2.fill(new RoundRectangle2D.Float(cx2, 21, cw, 24, 24, 24));
            Theme.textCentered(g2, mode.tag, cx2 + cw / 2f, 37, cf, mc);
        }
        g2.dispose();
    }
}
