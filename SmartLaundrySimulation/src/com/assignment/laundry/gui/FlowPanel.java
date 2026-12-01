package com.assignment.laundry.gui;

import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.CustomerStats.Stage;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Customer journey: Entrance → Washer queue → Washers → Dryer queue → Dryers → Payment queue → Kiosks → Completed.
 * Counts come from the real customer stages. Whenever a customer changes stage a small token with its id
 * glides from the old stage to the new one (kept subtle; at most a handful at a time).
 */
public class FlowPanel extends JComponent {

    private record Node(String label, Icons.Kind icon, Color color, Color tint) {}

    private static final Node[] NODES = {
            new Node("ENTRANCE",       Icons.Kind.USER,    new Color(0x5B6B8A), new Color(0xEEF1F7)),
            new Node("WASH QUEUE",   Icons.Kind.QUEUE,   Theme.YELLOW, Theme.YELLOW_BG),
            new Node("WASHERS",        Icons.Kind.WASHER,  Theme.BLUE,   Theme.BLUE_BG),
            new Node("DRY QUEUE",    Icons.Kind.QUEUE,   Theme.YELLOW, Theme.YELLOW_BG),
            new Node("DRYERS",         Icons.Kind.DRYER,   Theme.ORANGE, Theme.ORANGE_BG),
            new Node("PAY QUEUE",  Icons.Kind.QUEUE,   Theme.YELLOW, Theme.YELLOW_BG),
            new Node("KIOSKS",         Icons.Kind.CARD,    Theme.PURPLE, Theme.PURPLE_BG),
            new Node("COMPLETED",      Icons.Kind.CHECK,   Theme.GREEN,  Theme.GREEN_BG),
    };

    private static final class Token {
        final int from, to; final String label; final double t0; final boolean backwards;
        Token(int from, int to, String label) { this.from = from; this.to = to; this.label = label; t0 = Theme.seconds(); backwards = to < from; }
    }

    private final int[] counts = new int[NODES.length];
    private final double[] arrivedAt = new double[NODES.length];
    private int[] lastNode = new int[0];
    private final List<Token> tokens = new ArrayList<>();
    private final Deque<String> ticker = new ArrayDeque<>();

    public FlowPanel() { setPreferredSize(new Dimension(600, 112)); }

    public void reset() { lastNode = new int[0]; tokens.clear(); ticker.clear(); java.util.Arrays.fill(counts, 0); repaint(); }

    private static int nodeOf(Stage s) {
        return switch (s) {
            case SCHEDULED -> 0;
            case WASH_QUEUE, WASH_RETRY -> 1;
            case WASHING -> 2;
            case DRY_QUEUE -> 3;
            case DRYING -> 4;
            case PAY_QUEUE, PAY_RETRY -> 5;
            case PAYING -> 6;
            case COMPLETED -> 7;
            case STOPPED -> -1;
        };
    }

    public void update(List<CustomerStats> customers) {
        if (lastNode.length != customers.size()) { lastNode = new int[customers.size()]; }
        java.util.Arrays.fill(counts, 0);
        double now = Theme.seconds();
        for (int i = 0; i < customers.size(); i++) {
            CustomerStats c = customers.get(i);
            int n = nodeOf(c.stage);
            if (n >= 0) counts[n]++;
            if (n >= 0 && n != lastNode[i]) {
                if (tokens.size() < 12) tokens.add(new Token(lastNode[i], n, c.id()));
                arrivedAt[n] = now;
                ticker.addFirst(describe(c, n));
                while (ticker.size() > 4) ticker.removeLast();
                lastNode[i] = n;
            }
        }
        tokens.removeIf(t -> now - t.t0 > 0.9);
        repaint();
    }

    private static String describe(CustomerStats c, int node) {
        String where = switch (node) {
            case 0 -> "Entrance";
            case 1 -> "Washer Queue";
            case 3 -> "Dryer Queue";
            case 5 -> "Payment Queue";
            case 7 -> "COMPLETED";
            default -> c.resource.replace('-', ' ');
        };
        return c.id() + " → " + where;
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.quality(g);
        int w = getWidth(), n = NODES.length;
        int gap = 22;
        float nodeW = (w - gap * (n - 1)) / (float) n;
        float nodeH = 62, y = 2;
        double now = Theme.seconds();

        // connectors
        for (int i = 0; i < n - 1; i++) {
            float x1 = i * (nodeW + gap) + nodeW, x2 = x1 + gap;
            g2.setColor(Theme.alpha(Theme.TXT_MUTED, 150));
            g2.setStroke(new BasicStroke(1.6f));
            g2.drawLine(Math.round(x1 + 3), Math.round(y + nodeH / 2), Math.round(x2 - 3), Math.round(y + nodeH / 2));
            Icons.paint(g2, Icons.Kind.ARROW, x1 + 4, y + nodeH / 2 - 7, 14, Theme.TXT_MUTED);
        }
        // nodes
        for (int i = 0; i < n; i++) {
            Node nd = NODES[i];
            float x = i * (nodeW + gap);
            float glow = (float) Math.max(0, 1 - (now - arrivedAt[i]) / 0.8);
            g2.setColor(Theme.mix(nd.tint, Color.WHITE, 0.0f));
            RoundRectangle2D r = new RoundRectangle2D.Float(x, y, nodeW, nodeH, 14, 14);
            g2.fill(r);
            g2.setColor(Theme.alpha(nd.color, 70 + (int) (150 * glow)));
            g2.setStroke(new BasicStroke(1f + glow * 1.4f));
            g2.draw(r);
            // Captions are always written in full. If one line does not fit, wrap at the space
            // ("WASH" / "QUEUE"); only if that still does not fit is the little icon dropped.
            Font lf = Theme.font(Font.BOLD, 9f);
            String[] lines = {nd.label};
            boolean showIcon = true;
            float capX = x + 29, room = nodeW - 29 - 6;
            if (Theme.textWidth(g2, lf, nd.label) > room) {
                int sp = nd.label.indexOf(' ');
                if (sp > 0) lines = new String[]{nd.label.substring(0, sp), nd.label.substring(sp + 1)};
                int widest = 0;
                for (String ln : lines) widest = Math.max(widest, Theme.textWidth(g2, lf, ln));
                if (widest > room) { showIcon = false; capX = x + 10; room = nodeW - 16; }
                if (lines.length == 1 && Theme.textWidth(g2, lf, nd.label) > room) lf = Theme.font(Font.BOLD, 8.5f);
            }
            if (showIcon) Icons.paint(g2, nd.icon, x + 9, y + 8, 16, nd.color);
            if (lines.length == 1) Theme.text(g2, Theme.fit(g2, lf, lines[0], (int) room), capX, y + 21, lf, Theme.TXT_SEC);
            else {
                Theme.text(g2, lines[0], capX, y + 17, lf, Theme.TXT_SEC);
                Theme.text(g2, lines[1], capX, y + 28, lf, Theme.TXT_SEC);
            }
            Theme.text(g2, String.valueOf(counts[i]), x + 11, y + 52, Theme.font(Font.BOLD, 22f), nd.color == Theme.YELLOW ? new Color(0x9A6B00) : nd.color);
            String sub = i == 0 ? "not arrived" : i == 7 ? "served" : i % 2 == 1 ? "waiting" : "in service";
            float subX = x + 11 + Theme.textWidth(g2, Theme.font(Font.BOLD, 22f), String.valueOf(counts[i])) + 6;
            if (subX + Theme.textWidth(g2, Theme.font(Font.PLAIN, 9.5f), sub) <= x + nodeW - 4)      // skip the caption if it would not fit
                Theme.text(g2, sub, subX, y + 49, Theme.font(Font.PLAIN, 9.5f), Theme.TXT_MUTED);
        }
        // moving tokens
        Font tf = Theme.font(Font.BOLD, 10f);
        List<java.awt.geom.Rectangle2D> placed = new ArrayList<>();
        for (int ti = tokens.size() - 1; ti >= 0; ti--) {          // newest first; a token that would overlap another is not drawn
            Token t = tokens.get(ti);
            double p = Math.min(1, (now - t.t0) / 0.8);
            double e = p * p * (3 - 2 * p);                               // ease in/out
            int from = Math.max(0, t.from);
            float x1 = from * (nodeW + gap) + nodeW / 2, x2 = t.to * (nodeW + gap) + nodeW / 2;
            float x = (float) (x1 + (x2 - x1) * e);
            float ty = y + nodeH + 3 + (t.backwards ? 3 : 0);
            Color c = t.backwards ? Theme.RED : NODES[t.to].color;
            int tw = Theme.textWidth(g2, tf, t.label) + 14;
            java.awt.geom.Rectangle2D box = new java.awt.geom.Rectangle2D.Float(x - tw / 2f - 3, ty, tw + 6, 17);
            boolean clash = false;
            for (java.awt.geom.Rectangle2D o : placed) if (o.intersects(box)) { clash = true; break; }
            if (clash) continue;
            placed.add(box);
            int a = (int) (255 * Math.min(1, Math.min(p * 6, (1 - p) * 6 + 0.25)));
            g2.setColor(Theme.alpha(c, Math.min(255, a)));
            g2.fill(new RoundRectangle2D.Float(x - tw / 2f, ty, tw, 17, 17, 17));
            Theme.textCentered(g2, t.label, x, ty + 12.5f, tf, new Color(255, 255, 255, Math.min(255, a)));
        }
        // latest movements
        float tx = 0, ty = y + nodeH + 30;
        Theme.text(g2, "LATEST MOVEMENTS", tx, ty, Theme.font(Font.BOLD, 9f), Theme.TXT_MUTED);
        tx += Theme.textWidth(g2, Theme.font(Font.BOLD, 9f), "LATEST MOVEMENTS") + 12;
        Font mf = Theme.font(Font.BOLD, 10.5f);
        for (String s : ticker) {
            int sw = Theme.textWidth(g2, mf, s) + 16;
            if (tx + sw > w) break;
            g2.setColor(Theme.alpha(Theme.NAVY_600, 18));
            g2.fill(new RoundRectangle2D.Float(tx, ty - 13, sw, 19, 19, 19));
            Theme.text(g2, s, tx + 8, ty, mf, Theme.NAVY_700);
            tx += sw + 6;
        }
        g2.dispose();
    }
}
