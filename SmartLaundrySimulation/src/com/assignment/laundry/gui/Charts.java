package com.assignment.laundry.gui;

import com.assignment.laundry.util.SimClock;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Small chart components drawn with Java2D (no external library). */
public final class Charts {

    private Charts() {}

    public record Series(String name, Color color, double[] y) {}

    /** Multi-series line chart over simulation time. */
    public static class LineChart extends JComponent {
        private long[] t = new long[0];
        private List<Series> series = List.of();
        private double fixedMax;
        private String unit = "";
        private boolean fill;

        public LineChart(boolean fill) { this.fill = fill; setPreferredSize(new Dimension(300, 200)); }

        public void set(long[] t, List<Series> series, double fixedMax, String unit) {
            this.t = t; this.series = series; this.fixedMax = fixedMax; this.unit = unit; repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth(), h = getHeight();
            int l = 34, r = 8, top = 26, b = 22;
            int pw = w - l - r, ph = h - top - b;

            // legend
            float lx = 0;
            Font lf = Theme.font(Font.PLAIN, 10.5f);
            for (Series s : series) {
                g2.setColor(s.color); g2.fill(new RoundRectangle2D.Float(lx, 5, 12, 5, 5, 5));
                Theme.text(g2, s.name, lx + 17, 11, lf, Theme.TXT_SEC);
                lx += 17 + Theme.textWidth(g2, lf, s.name) + 16;
            }
            double max = fixedMax;
            if (max <= 0) { for (Series s : series) for (double v : s.y) max = Math.max(max, v); max = niceMax(max); }
            long tMax = t.length == 0 ? 60_000 : Math.max(10_000, t[t.length - 1]);

            // grid + y labels
            Font af = Theme.font(Font.PLAIN, 9.5f);
            for (int i = 0; i <= 4; i++) {
                float y = top + ph - ph * i / 4f;
                g2.setColor(i == 0 ? Theme.BORDER : new Color(0xEEF1F6));
                g2.drawLine(l, Math.round(y), l + pw, Math.round(y));
                String lab = fmt(max * i / 4);
                Theme.textRight(g2, lab, l - 5, y + 3.5f, af, Theme.TXT_MUTED);
            }
            if (!unit.isEmpty()) Theme.textRight(g2, unit, w, 11, af, Theme.TXT_MUTED);
            // x labels
            for (int i = 0; i <= 4; i++) {
                float x = l + pw * i / 4f;
                String xl = SimClock.mmss(tMax * i / 4);
                if (i == 4) Theme.textRight(g2, xl, w - 1, h - 6, af, Theme.TXT_MUTED);
                else Theme.textCentered(g2, xl, x, h - 6, af, Theme.TXT_MUTED);
            }
            if (t.length < 2) {
                Theme.textCentered(g2, "Waiting for simulation data...", l + pw / 2f, top + ph / 2f, Theme.font(Font.PLAIN, 11f), Theme.TXT_MUTED);
                g2.dispose(); return;
            }
            for (Series s : series) {
                Path2D line = new Path2D.Float();
                float lastX = 0, lastY = 0;
                for (int i = 0; i < t.length && i < s.y.length; i++) {
                    float x = l + pw * (t[i] / (float) tMax);
                    float y = top + ph - (float) (ph * Math.min(1, s.y[i] / max));
                    if (i == 0) line.moveTo(x, y); else line.lineTo(x, y);
                    lastX = x; lastY = y;
                }
                if (fill) {
                    Path2D area = new Path2D.Float(line);
                    area.lineTo(lastX, top + ph); area.lineTo(l, top + ph); area.closePath();
                    g2.setPaint(new GradientPaint(0, top, Theme.alpha(s.color, 60), 0, top + ph, Theme.alpha(s.color, 4)));
                    g2.fill(area);
                    fill = true;
                }
                g2.setColor(s.color); g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(line);
                g2.setColor(Color.WHITE); g2.fillOval(Math.round(lastX) - 4, Math.round(lastY) - 4, 8, 8);
                g2.setColor(s.color); g2.setStroke(new BasicStroke(2f)); g2.drawOval(Math.round(lastX) - 4, Math.round(lastY) - 4, 8, 8);
            }
            g2.dispose();
        }

        private static double niceMax(double v) {
            if (v <= 4) return 4;
            double p = Math.pow(10, Math.floor(Math.log10(v)));
            for (double m : new double[]{1, 2, 2.5, 4, 5, 8, 10}) if (m * p >= v) return m * p;
            return v;
        }
        private static String fmt(double v) { return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.1f", v); }
    }

    /** Horizontal bars, one per row (used for per-machine utilisation). */
    public static class BarList extends JComponent {
        public record Bar(String label, double frac, Color color, String text) {}
        private List<Bar> bars = new ArrayList<>();
        public BarList() { setPreferredSize(new Dimension(300, 200)); }
        public void set(List<Bar> b) { bars = b; repaint(); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int n = Math.max(1, bars.size());
            float rowH = Math.min(22f, getHeight() / (float) n);
            Font f = Theme.font(Font.PLAIN, 10.5f);
            for (int i = 0; i < bars.size(); i++) {
                Bar b = bars.get(i);
                float y = i * rowH;
                Theme.text(g2, b.label, 0, y + rowH / 2 + 4, f, Theme.TXT_SEC);
                float x0 = 72, bw = getWidth() - x0 - 46;
                Theme.bar(g2, x0, y + rowH / 2 - 4, bw, 8, b.frac, b.color, Theme.TRACK);
                Theme.textRight(g2, b.text, getWidth(), y + rowH / 2 + 4, Theme.font(Font.BOLD, 10.5f), Theme.TXT);
            }
            g2.dispose();
        }
    }

    /** One stacked bar plus a legend: where does the average customer's time go? */
    public static class StackedBar extends JComponent {
        public record Seg(String label, double ms, Color color) {}
        private List<Seg> segs = new ArrayList<>();
        public StackedBar() { setPreferredSize(new Dimension(300, 200)); }
        public void set(List<Seg> s) { segs = s; repaint(); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth();
            double total = 0; for (Seg s : segs) total += s.ms;
            Theme.text(g2, "Average time per customer", 0, 12, Theme.font(Font.BOLD, 10.5f), Theme.TXT_SEC);
            Theme.textRight(g2, String.format("%.1fs total", total / 1000), w, 12, Theme.font(Font.BOLD, 11f), Theme.TXT);
            if (total <= 0) { Theme.text(g2, "Waiting for the first customers to finish...", 0, 60, Theme.font(Font.PLAIN, 11f), Theme.TXT_MUTED); g2.dispose(); return; }
            float x = 0, y = 24, bh = 26;
            Shape old = g2.getClip();
            g2.clip(new RoundRectangle2D.Float(0, y, w, bh, 10, 10));
            for (Seg s : segs) {
                float sw = (float) (s.ms / total * w);
                g2.setColor(s.color); g2.fillRect(Math.round(x), Math.round(y), Math.round(sw) + 1, Math.round(bh));
                x += sw;
            }
            g2.setClip(old);
            Font f = Theme.font(Font.PLAIN, 11f);
            int cols = 2; float cw = w / (float) cols;
            for (int i = 0; i < segs.size(); i++) {
                Seg s = segs.get(i);
                float px = (i % cols) * cw, py = 72 + (i / cols) * 26;
                g2.setColor(s.color); g2.fill(new RoundRectangle2D.Float(px, py - 9, 10, 10, 4, 4));
                Theme.text(g2, s.label, px + 16, py, f, Theme.TXT_SEC);
                Theme.textRight(g2, String.format("%.1fs", s.ms / 1000), px + cw - 14, py, Theme.font(Font.BOLD, 11f), Theme.TXT);
            }
            g2.dispose();
        }
    }
}
