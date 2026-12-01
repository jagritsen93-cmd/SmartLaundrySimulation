package com.assignment.laundry.gui;

import com.assignment.laundry.config.SimulationConfig;
import com.assignment.laundry.model.Machine;
import com.assignment.laundry.service.PaymentService;
import com.assignment.laundry.service.PaymentService.CongestionPhase;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.util.SimClock;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Congestion alert. Everything shown comes from PaymentService: the kiosk states, the payment queue length,
 * the owner call (with its reason) and the repair countdown. Hidden in a normal run.
 */
public class CongestionPanel extends JComponent {

    private enum View { HIDDEN, ARMED, ALERT, RESOLVED }

    private View view = View.HIDDEN;
    private LaundrySimulation sim;
    private boolean scenarioSelected;
    private long now;

    private boolean lastNarrow;

    public CongestionPanel() {
        setVisible(false);
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                if (isNarrow() != lastNarrow) { lastNarrow = isNarrow(); revalidate(); }   // alert needs a second row
            }
        });
    }

    private boolean isNarrow() { return getWidth() > 0 && getWidth() < WIDE; }

    @Override public Dimension getMinimumSize() { return new Dimension(100, getPreferredSize().height); }

    @Override public Dimension getPreferredSize() {
        int h = view == View.ARMED ? 50 : view == View.HIDDEN ? 0 : isNarrow() ? 244 : 132;
        return new Dimension(100, h);
    }

    public void update(LaundrySimulation sim, boolean scenarioSelected) {
        this.sim = sim; this.scenarioSelected = scenarioSelected;
        PaymentService ps = sim.getPaymentService();
        now = sim.getClock().now();
        CongestionPhase ph = ps.getPhase();
        View v;
        if (ph == CongestionPhase.KIOSKS_OFFLINE || ph == CongestionPhase.OWNER_CALLED) v = View.ALERT;
        else if (ph == CongestionPhase.RESOLVED) v = View.RESOLVED;
        else if (scenarioSelected) v = View.ARMED;
        else v = View.HIDDEN;
        if (v != view) {
            view = v;
            setVisible(v != View.HIDDEN);
            revalidate();
        }
        if (v != View.HIDDEN) repaint();
    }

    /** Below this width the owner box moves to a second row so nothing has to be squeezed. */
    private static final int WIDE = 1250;

    @Override protected void paintComponent(Graphics g) {
        if (view == View.HIDDEN || sim == null) return;
        Graphics2D g2 = Theme.quality(g);
        int w = getWidth() - 4, h = getHeight() - 6;
        PaymentService ps = sim.getPaymentService();

        if (view == View.ARMED) { paintArmed(g2, w, h); g2.dispose(); return; }

        final boolean narrow = isNarrow();
        boolean ok = view == View.RESOLVED;
        float pulse = ok ? 0 : Theme.pulse(1.2);
        Color a = ok ? new Color(0x0F5132) : Theme.mix(new Color(0x7F1D1D), new Color(0x991B1B), pulse);
        Color b = ok ? new Color(0x15803D) : Theme.mix(new Color(0xB91C1C), new Color(0xDC2626), pulse);
        Theme.shadow(g2, 1, 1, w, h, 18);
        g2.setPaint(new GradientPaint(0, 0, a, w, 0, b));
        g2.fill(new RoundRectangle2D.Float(1, 1, w - 1, h - 1, 18, 18));
        if (!ok) {
            g2.setColor(Theme.alpha(new Color(0xFCA5A5), 90 + (int) (130 * pulse)));
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new RoundRectangle2D.Float(2, 2, w - 3, h - 3, 18, 18));
        }
        Color white = Color.WHITE, soft = new Color(255, 255, 255, 190);
        CongestionPhase ph = ps.getPhase();
        int q = ps.getWaitingQueue(), th = SimulationConfig.QUEUE_THRESHOLD;

        // ── section positions (every text below is fitted to its section) ──
        int ax = 20, bx = narrow ? 290 : 300, tw = narrow ? 118 : 130;
        int cx = bx + 2 * tw + 10 + 30;
        int cw = narrow ? Math.max(170, w - cx - 20) : 250;

        // A: headline
        Icons.paint(g2, ok ? Icons.Kind.CHECK : Icons.Kind.WARNING, ax, 28, 44, white);
        int roomA = bx - 14 - (ax + 58);
        Font hf = Theme.font(Font.BOLD, narrow ? 16f : 18f);
        Theme.text(g2, Theme.fit(g2, hf, ok ? "KIOSKS RESTORED" : "CONGESTION ALERT", roomA), ax + 58, 52, hf, white);
        Font sf = Theme.font(Font.PLAIN, 11.5f);
        String sub = ok ? "Owner repaired both kiosks" : (narrow ? "Both kiosks OFFLINE" : "Both payment kiosks are OFFLINE");
        Theme.text(g2, Theme.fit(g2, sf, sub, roomA), ax + 58, 71, sf, soft);
        long outageMs = Math.max(0, (ok ? ps.getOwnerCalledMs() : now) - Math.max(0, ps.getOutageStartMs()));
        Font bf2 = Theme.font(Font.BOLD, 11.5f);
        Theme.text(g2, Theme.fit(g2, bf2, ok ? "Queue peaked at " + sim.getStats().getMaxPaymentQueueLength()
                : "Offline for " + SimClock.mmss(outageMs), roomA), ax + 58, 90, bf2, soft);

        // B: kiosks
        Machine[] ks = ps.getKiosks();
        Font kf = Theme.font(Font.BOLD, 9.5f);
        for (int i = 0; i < Math.min(2, ks.length); i++) {
            int x = bx + i * (tw + 10);
            g2.setColor(new Color(255, 255, 255, 34)); g2.fill(new RoundRectangle2D.Float(x, 22, tw, 88, 14, 14));
            Theme.text(g2, Theme.fit(g2, kf, "KIOSK " + ks[i].getId(), tw - 20), x + 12, 44, kf, soft);
            boolean off = ks[i].getState() == com.assignment.laundry.model.MachineState.OFFLINE
                    || ks[i].getState() == com.assignment.laundry.model.MachineState.FAILED;
            g2.setColor(ok || !off ? new Color(0x86EFAC) : new Color(0xFFB4B4)); g2.fillOval(x + 12, 60, 11, 11);
            Font of = Theme.font(Font.BOLD, 13f);
            Theme.text(g2, Theme.fit(g2, of, ok ? "ONLINE" : off ? "OFFLINE" : "FINISHING", tw - 40), x + 29, 70, of, white);
            Theme.text(g2, Theme.fit(g2, Theme.font(Font.PLAIN, 10f), ok ? "repaired" : "out of service", tw - 20), x + 12, 94, Theme.font(Font.PLAIN, 10f), soft);
        }

        // C: payment queue
        Theme.text(g2, "PAYMENT QUEUE", cx, 38, Theme.font(Font.BOLD, 10f), soft);
        String big = q >= th && !ok ? q + "+" : String.valueOf(q);
        Font nf = Theme.font(Font.BOLD, 40f);
        Theme.text(g2, big, cx, 80, nf, white);
        int lx = cx + Theme.textWidth(g2, nf, big) + 10;
        Font lf = Theme.font(Font.BOLD, 10.5f);
        Theme.text(g2, Theme.fit(g2, lf, "CUSTOMERS WAITING", cx + cw - lx), lx, 80, lf, soft);
        Theme.bar(g2, cx, 92, cw, 8, (double) q / th, ok ? new Color(0x86EFAC) : new Color(0xFFD1D1), new Color(255, 255, 255, 50));
        Theme.text(g2, Theme.fit(g2, Theme.font(Font.PLAIN, 10f), "owner is called at " + th, cw), cx, 115, Theme.font(Font.PLAIN, 10f), soft);

        // D: owner (second row when the window is narrow)
        int dx, dy, dw;
        if (narrow) { dx = 14; dy = 128; dw = w - 28; } else { dx = cx + cw + 30; dy = 18; dw = w - dx - 18; }
        g2.setColor(new Color(255, 255, 255, 36)); g2.fill(new RoundRectangle2D.Float(dx, dy, dw, 96, 14, 14));
        int tx = dx + 54, room = dw - 54 - 14;
        Font t1 = Theme.font(Font.BOLD, 14f), t2 = Theme.font(Font.PLAIN, 11f), t3 = Theme.font(Font.BOLD, 11.5f);
        if (ph == CongestionPhase.KIOSKS_OFFLINE) {
            Icons.paint(g2, Icons.Kind.BELL, dx + 16, dy + 32, 26, new Color(255, 255, 255, 150));
            Theme.text(g2, Theme.fit(g2, t1, "OWNER NOT CALLED YET", room), tx, dy + 34, t1, white);
            Theme.text(g2, Theme.fit(g2, t2, "Called when " + th + " customers are waiting", room), tx, dy + 54, t2, soft);
            Theme.text(g2, Theme.fit(g2, t3, "(" + q + " / " + th + ")", room), tx, dy + 74, t3, soft);
        } else {
            float sh = ok ? 0 : (float) Math.sin(Theme.seconds() * 14) * 2f;
            Icons.paint(g2, ok ? Icons.Kind.CHECK : Icons.Kind.BELL, dx + 16 + sh, dy + 30, 28, white);
            Theme.text(g2, Theme.fit(g2, Theme.font(Font.BOLD, 15f), ok ? "OWNER REPAIRED KIOSKS" : "OWNER CALLED", room), tx, dy + 34, Theme.font(Font.BOLD, 15f), white);
            Theme.text(g2, Theme.fit(g2, t2, "Reason: " + ps.getOwnerReason() + ".", room), tx, dy + 54, t2, soft);
            long left = Math.max(0, ps.getOwnerCalledMs() + SimulationConfig.OWNER_REPAIR_MS - now);
            Theme.text(g2, Theme.fit(g2, t3, ok ? "Payments resumed" : String.format("Repairing kiosks... %.1fs", left / 1000.0), room), tx, dy + 74, t3, white);
        }
        g2.dispose();
    }

    private void paintArmed(Graphics2D g2, int w, int h) {
        Theme.card(g2, 1, 1, w, h, 14, Theme.RED_BG, Theme.alpha(Theme.RED, 110));
        Icons.paint(g2, Icons.Kind.CONGEST, 16, (h - 22) / 2f + 2, 22, Theme.RED);
        Theme.text(g2, "CONGESTED SCENARIO", 50, 22, Theme.font(Font.BOLD, 12f), Theme.RED);
        String msg;
        if (!sim.isRunning()) {
            msg = "Selected. After START both payment kiosks will fail at "
                    + SimClock.mmss(SimulationConfig.CONGESTION_TRIGGER_MS) + " and the owner is called when "
                    + SimulationConfig.QUEUE_THRESHOLD + " customers are waiting.";
        } else {
            long left = Math.max(0, SimulationConfig.CONGESTION_TRIGGER_MS - now);
            msg = String.format("Armed: both payment kiosks fail in %.0fs. Payment queue is %d.", left / 1000.0, sim.getPaymentService().getWaitingQueue());
        }
        Theme.text(g2, Theme.fit(g2, Theme.font(Font.PLAIN, 11.5f), msg, w - 70), 50, 38, Theme.font(Font.PLAIN, 11.5f), Theme.TXT_SEC);
    }

    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
}
