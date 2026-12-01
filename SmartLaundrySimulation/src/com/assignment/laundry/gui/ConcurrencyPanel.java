package com.assignment.laundry.gui;

import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.CustomerStats.Stage;
import com.assignment.laundry.model.Machine;
import com.assignment.laundry.model.MachineState;
import com.assignment.laundry.simulation.LaundrySimulation;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * "Concurrent activity": proof that many threads work at the same time.
 * Thread counts come from the real JVM thread states ({@link Thread#getState()}), the operations list from
 * the machines' current occupants.
 */
public class ConcurrencyPanel extends JComponent {

    private final List<String> working = new ArrayList<>();
    private int alive, waitingCnt, finished, notStarted;
    private int sRunnable, sTimed, sWaiting, sBlocked, sTerminated;
    private final List<String[]> ops = new ArrayList<>();       // {machine, customer, colorKey}
    private int simultaneous;
    private int total;

    public ConcurrencyPanel() { setPreferredSize(new Dimension(380, 300)); }

    public void update(LaundrySimulation sim) {
        working.clear(); ops.clear();
        alive = waitingCnt = finished = notStarted = 0;
        sRunnable = sTimed = sWaiting = sBlocked = sTerminated = 0;
        List<CustomerStats> cs = sim.getCustomers();
        total = cs.size();
        for (CustomerStats c : cs) {
            Stage s = c.stage;
            if (s == Stage.COMPLETED || s == Stage.STOPPED) finished++;
            else if (s == Stage.SCHEDULED) notStarted++;
            else if (s == Stage.WASHING || s == Stage.DRYING || s == Stage.PAYING) { alive++; working.add(c.threadName()); }
            else { alive++; waitingCnt++; }
            Thread t = c.thread;
            if (t != null) switch (t.getState()) {
                case RUNNABLE -> sRunnable++;
                case TIMED_WAITING -> sTimed++;
                case WAITING -> sWaiting++;
                case BLOCKED -> sBlocked++;
                case TERMINATED -> sTerminated++;
                default -> {}
            }
        }
        simultaneous = 0;
        add(sim.getWasherService().getMachines(), "W");
        add(sim.getDryerService().getMachines(), "D");
        add(sim.getPaymentService().getKiosks(), "K");
        repaint();
    }

    private void add(Machine[] ms, String key) {
        for (Machine m : ms) {
            MachineState st = m.getState();
            int occ = m.getOccupantId();
            boolean busy = st == MachineState.BUSY;
            if (busy) simultaneous++;
            String who = switch (st) {
                case BUSY -> Theme.customerId(occ);
                case FAILED -> "FAILED";
                case RETRYING -> "REPAIR";
                case OFFLINE -> "OFFLINE";
                default -> "idle";
            };
            ops.add(new String[]{m.toString().replace('-', ' '), who, key + (busy ? "1" : "0") + (st == MachineState.FAILED || st == MachineState.OFFLINE ? "E" : "")});
        }
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.quality(g);
        int w = getWidth();
        Font cap = Theme.font(Font.BOLD, 10f);

        // ── ACTIVE THREADS ───────────────────────────────────────────────
        Theme.text(g2, "ACTIVE THREADS", 0, 11, cap, Theme.TXT_SEC);
        Theme.textRight(g2, alive + " in system  ·  " + working.size() + " being served", w, 11, Theme.font(Font.BOLD, 10.5f), Theme.BLUE);

        // segmented bar: being served / waiting / finished / not arrived
        float bx = 0, by = 20, bw = w, bh = 9;
        g2.setColor(Theme.TRACK); g2.fill(new RoundRectangle2D.Float(bx, by, bw, bh, bh, bh));
        float tot = Math.max(1, total);
        float x = bx;
        int[] vals = {working.size(), waitingCnt, finished};
        Color[] cols = {Theme.BLUE, Theme.YELLOW, Theme.GREEN};
        Shape old = g2.getClip();
        g2.clip(new RoundRectangle2D.Float(bx, by, bw, bh, bh, bh));
        for (int i = 0; i < 3; i++) {
            float sw = vals[i] / tot * bw;
            g2.setColor(cols[i]); g2.fill(new Rectangle2D.Float(x, by, sw, bh)); x += sw;
        }
        g2.setClip(old);
        float lx = 0; Font lf = Theme.font(Font.PLAIN, 10.5f);
        String[] names = {"being served", "waiting", "finished"};
        for (int i = 0; i < 3; i++) {
            g2.setColor(cols[i]); g2.fillOval(Math.round(lx), 37, 7, 7);
            String s = vals[i] + " " + names[i];
            Theme.text(g2, s, lx + 11, 45, lf, Theme.TXT_SEC);
            lx += 11 + Theme.textWidth(g2, lf, s) + 14;
        }

        // chips of threads currently being served
        Font cf = Theme.font(Font.BOLD, 10.5f);
        float cx = 0, cy = 54; int chipW = (w - 3 * 6) / 4;
        int shown = Math.min(working.size(), 8);
        for (int i = 0; i < shown; i++) {
            float px = (i % 4) * (chipW + 6), py = cy + (i / 4) * 25;
            g2.setColor(Theme.BLUE_BG); g2.fill(new RoundRectangle2D.Float(px, py, chipW, 21, 10, 10));
            g2.setColor(Theme.BLUE);
            g2.fillOval(Math.round(px + 8), Math.round(py + 7), 7, 7);
            Theme.text(g2, working.get(i), px + 20, py + 14.5f, cf, Theme.BLUE);
        }
        if (working.size() > shown) Theme.text(g2, "+" + (working.size() - shown) + " more threads working", 0, cy + 61, lf, Theme.TXT_MUTED);
        if (working.isEmpty()) Theme.text(g2, "No customer is being served yet", 0, cy + 14, lf, Theme.TXT_MUTED);

        // real JVM thread states
        float sy = 128;
        Font mf = Theme.mono(Font.PLAIN, 10f);
        Theme.text(g2, "JVM thread states:", 0, sy, Theme.font(Font.BOLD, 9.5f), Theme.TXT_MUTED);
        Theme.text(g2, "TIMED_WAITING " + sTimed + "  WAITING " + sWaiting + "  RUNNABLE " + sRunnable
                + "  TERMINATED " + sTerminated, 0, sy + 14, mf, Theme.TXT_SEC);

        // ── CONCURRENT OPERATIONS ────────────────────────────────────────
        float oy = 166;
        g2.setColor(Theme.BORDER); g2.drawLine(0, (int) oy - 12, w, (int) oy - 12);
        Theme.text(g2, "CONCURRENT OPERATIONS", 0, oy + 4, cap, Theme.TXT_SEC);
        Theme.textRight(g2, simultaneous + " simultaneous", w, oy + 4, Theme.font(Font.BOLD, 10.5f), simultaneous > 0 ? Theme.GREEN : Theme.TXT_MUTED);
        int rows = 6, colW = w / 2;
        for (int i = 0; i < ops.size(); i++) {
            String[] o = ops.get(i);
            int col, row;
            if (i < 6) { col = 0; row = i; } else { col = 1; row = i - 6; }
            if (row >= rows + 1) continue;
            float px = col * colW, py = oy + 22 + row * 19;
            char k = o[2].charAt(0);
            boolean busy = o[2].charAt(1) == '1', err = o[2].endsWith("E");
            Color c = k == 'W' ? Theme.BLUE : k == 'D' ? Theme.ORANGE : Theme.PURPLE;
            g2.setColor(busy ? c : err ? Theme.RED : Theme.TXT_MUTED);
            g2.fillOval(Math.round(px), Math.round(py - 8), 8, 8);
            Theme.text(g2, o[0], px + 14, py, Theme.font(Font.PLAIN, 11f), Theme.TXT);
            Theme.text(g2, "→", px + 74, py, Theme.font(Font.PLAIN, 11f), Theme.TXT_MUTED);
            Theme.text(g2, o[1], px + 90, py, Theme.font(busy || err ? Font.BOLD : Font.PLAIN, 11f),
                    busy ? c : err ? Theme.RED : Theme.TXT_MUTED);
        }
        g2.dispose();
    }

}
