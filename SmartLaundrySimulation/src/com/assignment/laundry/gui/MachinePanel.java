package com.assignment.laundry.gui;

import com.assignment.laundry.model.Machine;
import com.assignment.laundry.model.Machine.Snapshot;
import com.assignment.laundry.model.MachineState;
import com.assignment.laundry.util.SimClock;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/**
 * One washer / dryer / kiosk card. It reads the machine's immutable snapshot at paint time, so what is
 * shown is always a consistent state taken straight from the running simulation (nothing is cached or faked).
 */
public class MachinePanel extends JPanel {

    private final Machine  machine;
    private final SimClock clock;

    public MachinePanel(Machine machine, SimClock clock) {
        this.machine = machine;
        this.clock   = clock;
        setOpaque(false);
        setPreferredSize(new Dimension(150, 158));
    }

    /** True while something on the card moves (drum, pulse, countdown), so the animation timer repaints it. */
    public boolean needsAnimation() {
        Snapshot s = machine.snapshot();
        return s.state() != MachineState.AVAILABLE || clock.now() - s.lastDoneAtMs() < 1600;
    }

    private Color mainColor() {
        return switch (machine.getType()) { case WASHER -> Theme.BLUE; case DRYER -> Theme.ORANGE; case PAYMENT -> Theme.PURPLE; };
    }
    private Color mainTint() {
        return switch (machine.getType()) { case WASHER -> Theme.BLUE_BG; case DRYER -> Theme.ORANGE_BG; case PAYMENT -> Theme.PURPLE_BG; };
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.quality(g);
        Snapshot s = machine.snapshot();
        long now = clock.now();
        Machine.Type type = machine.getType();
        int w = getWidth() - 3, h = getHeight() - 5;

        boolean flash = s.state() == MachineState.AVAILABLE && s.lastDoneCustomer() >= 0 && now - s.lastDoneAtMs() < 1500;
        Color accent, tint, border;
        String pill, line1, line2, line3 = "";
        double frac = 0; Color barColor; String timeText = "", pctText = "";
        boolean showBar = true;
        String verb = switch (type) { case WASHER -> "Washing..."; case DRYER -> "Drying..."; case PAYMENT -> "Processing payment..."; };

        switch (s.state()) {
            case BUSY -> {
                accent = mainColor(); tint = mainTint();
                border = Theme.alpha(accent, 90 + (int) (90 * Theme.pulse(1.4)));
                pill = switch (type) { case WASHER -> "WASHING"; case DRYER -> "DRYING"; case PAYMENT -> "PROCESSING"; };
                line1 = "Customer " + Theme.customerId(s.occupantId());
                line2 = verb;
                frac = s.fraction(now); barColor = accent;
                timeText = String.format("%.1fs / %.1fs", s.elapsedMs(now) / 1000.0, s.phaseDurationMs() / 1000.0);
                pctText = Math.round(frac * 100) + "%";
            }
            case FAILED -> {
                accent = Theme.RED; tint = Theme.RED_BG;
                border = Theme.alpha(Theme.RED, 120 + (int) (110 * Theme.pulse(0.8)));
                pill = "FAILED";
                line1 = s.occupantId() >= 0 ? "Customer " + Theme.customerId(s.occupantId()) : "";
                line2 = type == Machine.Type.PAYMENT ? "PAYMENT FAILURE" : "MACHINE FAILURE";
                line3 = type == Machine.Type.PAYMENT
                        ? String.format("Retrying in %ds...", (int) Math.ceil(s.remainingMs(now) / 1000.0))
                        : "Wash aborted";
                frac = 1 - s.fraction(now); barColor = Theme.RED;
                timeText = String.format("%.1fs left", s.remainingMs(now) / 1000.0);
            }
            case RETRYING -> {
                accent = Theme.YELLOW; tint = Theme.YELLOW_BG;
                border = Theme.alpha(Theme.YELLOW, 130 + (int) (80 * Theme.pulse(1.0)));
                pill = "RETRYING";
                line1 = "Customer " + Theme.customerId(s.occupantId());
                line2 = "RETRYING...";
                line3 = String.format("Repair: %ds", (int) Math.ceil(s.remainingMs(now) / 1000.0));
                frac = 1 - s.fraction(now); barColor = Theme.YELLOW;
                timeText = String.format("%.1fs left", s.remainingMs(now) / 1000.0);
            }
            case OFFLINE -> {
                accent = Theme.RED; tint = new Color(0xF4E6E8); border = Theme.alpha(Theme.RED, 150);
                pill = "OFFLINE"; line1 = "Out of service"; line2 = "OFFLINE"; line3 = "Waiting for owner";
                barColor = Theme.RED; showBar = false;
            }
            default -> {
                accent = Theme.GREEN;
                if (flash) {
                    tint = Theme.GREEN_BG; border = Theme.alpha(Theme.GREEN, 140);
                    pill = "COMPLETED"; line1 = Theme.customerId(s.lastDoneCustomer()) + " finished"; line2 = "Completed";
                } else {
                    tint = Color.WHITE; border = Theme.BORDER;
                    pill = "AVAILABLE"; line1 = "No customer"; line2 = "Ready";
                }
                barColor = Theme.GREEN; frac = 0;
                timeText = flash ? "" : "—";
            }
        }

        // ── card ────────────────────────────────────────────────────────
        Theme.shadow(g2, 1, 1, w, h, 16);
        RoundRectangle2D card = new RoundRectangle2D.Float(1, 1, w - 1, h - 1, 16, 16);
        g2.setColor(tint); g2.fill(card);
        Shape old = g2.getClip();
        g2.clip(card);
        g2.setColor(accent); g2.fillRect(0, 0, w + 2, 4);
        g2.setClip(old);
        g2.setColor(border); g2.setStroke(new BasicStroke(s.state() == MachineState.AVAILABLE && !flash ? 1f : 1.6f));
        g2.draw(card);

        // ── header: animated icon + name ────────────────────────────────
        paintIcon(g2, 14, 12, 32, type, s.state(), accent, flash);
        Theme.text(g2, machine.toString().replace('-', ' '), 54, 26, Theme.font(Font.BOLD, 14f), Theme.TXT);
        Theme.text(g2, type == Machine.Type.PAYMENT ? "PAYMENT" : type.name(), 54, 39,
                Theme.font(Font.PLAIN, 9.5f), Theme.TXT_MUTED);

        // ── pill ────────────────────────────────────────────────────────
        Color pillFg = accent == Theme.YELLOW ? new Color(0x9A6B00) : accent;
        Theme.pill(g2, pill, 14, 49, Theme.font(Font.BOLD, 10f), pillFg, Theme.alpha(accent, 28), true);

        // ── text rows ───────────────────────────────────────────────────
        int tw = w - 26;
        // customer line: "Customer C07" -> smaller font -> just "C07"; the id itself is never cut
        Font f1 = Theme.font(Font.BOLD, 13f);
        String l1 = line1;
        if (Theme.textWidth(g2, f1, l1) > tw) f1 = Theme.font(Font.BOLD, 11.5f);
        if (Theme.textWidth(g2, f1, l1) > tw && l1.startsWith("Customer ")) { l1 = l1.substring(9); f1 = Theme.font(Font.BOLD, 13f); }
        Theme.text(g2, Theme.fit(g2, f1, l1, tw), 14, 83, f1, s.occupantId() >= 0 || flash ? Theme.TXT : Theme.TXT_MUTED);

        // status line: shrink the font, then drop the little icon, then use the short wording
        boolean hasIcon = s.state() == MachineState.FAILED || s.state() == MachineState.OFFLINE || flash;
        Color c2 = s.state() == MachineState.AVAILABLE && !flash ? Theme.TXT_SEC : (accent == Theme.YELLOW ? new Color(0x9A6B00) : accent);
        String alt2 = type == Machine.Type.PAYMENT && s.state() == MachineState.BUSY ? "Processing..."
                : s.state() == MachineState.FAILED ? (type == Machine.Type.PAYMENT ? "PAY FAILURE" : "FAILURE") : line2;
        Font f2 = Theme.font(Font.BOLD, 11.5f);
        int x2 = hasIcon ? 31 : 14;
        if (Theme.textWidth(g2, f2, line2) > w - x2 - 10) f2 = Theme.font(Font.BOLD, 10f);
        if (hasIcon && Theme.textWidth(g2, f2, line2) > w - x2 - 10) { x2 = 14; hasIcon = false; }           // no room for the icon
        String shown = Theme.fitAlt(g2, f2, w - x2 - 10, line2, alt2);
        if (hasIcon) Icons.paint(g2, s.state() == MachineState.OFFLINE ? Icons.Kind.OFFLINE : flash ? Icons.Kind.CHECK : Icons.Kind.WARNING, 14, 91, 13, flash ? Theme.GREEN : accent);
        Theme.text(g2, shown, x2, 101, f2, c2);
        if (!line3.isEmpty()) Theme.text(g2, Theme.fit(g2, Theme.font(Font.PLAIN, 10.5f), line3, tw), 14, 115, Theme.font(Font.PLAIN, 10.5f), Theme.TXT_SEC);

        // ── progress ────────────────────────────────────────────────────
        if (showBar) {
            Theme.bar(g2, 14, h - 29, w - 26, 7, frac, barColor, s.state() == MachineState.AVAILABLE && !flash ? Theme.TRACK : Theme.alpha(accent, 40));
            Theme.text(g2, timeText, 14, h - 8, Theme.font(Font.PLAIN, 10.5f), Theme.TXT_SEC);
            if (!pctText.isEmpty()) Theme.textRight(g2, pctText, w - 12, h - 8, Theme.font(Font.BOLD, 10.5f), accent);
        }
        g2.dispose();
    }

    // ── animated machine icon ───────────────────────────────────────────
    private void paintIcon(Graphics2D g0, int x, int y, int size, Machine.Type type, MachineState st, Color c, boolean flash) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(x, y);
        double t = Theme.seconds();
        boolean busy = st == MachineState.BUSY;
        if (st == MachineState.FAILED) {
            Icons.paint(g, Icons.Kind.WARNING, 2, 2, size - 4, Theme.alpha(c, 150 + (int) (105 * Theme.pulse(0.7))));
            g.dispose(); return;
        }
        if (st == MachineState.OFFLINE) { Icons.paint(g, Icons.Kind.OFFLINE, 2, 2, size - 4, c); g.dispose(); return; }

        Color body = st == MachineState.AVAILABLE ? (flash ? Theme.GREEN : Theme.TXT_MUTED) : c;
        g.setColor(Theme.alpha(body, 40));
        g.fill(new RoundRectangle2D.Float(2, 1, size - 4, size - 2, 8, 8));
        g.setColor(body);
        g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new RoundRectangle2D.Float(2, 1, size - 4, size - 2, 8, 8));

        if (type == Machine.Type.PAYMENT) {
            // terminal: screen with a scanning line while processing
            g.draw(new RoundRectangle2D.Float(7, 6, size - 14, 10, 3, 3));
            if (busy) {
                float sy = 7 + (float) ((t * 14) % 8);
                g.setColor(Theme.alpha(c, 200)); g.draw(new Line2D.Float(9, sy, size - 9, sy));
            }
            g.setColor(body);
            for (int i = 0; i < 3; i++) g.fill(new Ellipse2D.Float(8 + i * 6, size - 10, 3, 3));
        } else {
            // round drum; spokes rotate while the machine works (dryer spins faster)
            float cx = size / 2f, cy = size / 2f + 3, r = size / 2f - 7;
            g.draw(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
            if (busy) {
                double ang = t * (type == Machine.Type.DRYER ? 7.0 : 4.5);
                g.setColor(c);
                for (int i = 0; i < 3; i++) {
                    double a = ang + i * 2 * Math.PI / 3;
                    g.draw(new Line2D.Double(cx, cy, cx + Math.cos(a) * (r - 1.5), cy + Math.sin(a) * (r - 1.5)));
                }
            } else {
                g.fill(new Ellipse2D.Float(cx - 2, cy - 2, 4, 4));
            }
            g.fill(new Ellipse2D.Float(6, 4, 2.4f, 2.4f));
            if (busy && type == Machine.Type.DRYER) {          // heat shimmer
                g.setColor(Theme.alpha(c, 120));
                float o = (float) ((t * 6) % 3);
                g.draw(new Line2D.Float(size - 10, 5 - o * 0.2f, size - 6, 5 - o * 0.2f));
            }
        }
        g.dispose();
    }
}
