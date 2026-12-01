package com.assignment.laundry.gui;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Colours, fonts and small painting helpers shared by every GUI class. */
public final class Theme {

    private Theme() {}

    // ── Dark navy chrome (header + sidebar) ─────────────────────────────
    public static final Color NAVY_950 = new Color(0x070D1C);
    public static final Color NAVY_900 = new Color(0x0B1428);
    public static final Color NAVY_800 = new Color(0x111D38);
    public static final Color NAVY_700 = new Color(0x1B2A4D);
    public static final Color NAVY_600 = new Color(0x273B69);
    public static final Color ON_DARK       = new Color(0xE8EEFA);
    public static final Color ON_DARK_MUTED = new Color(0x8C9CC0);

    // ── Light content area ──────────────────────────────────────────────
    public static final Color PAGE_BG   = new Color(0xEDF1F8);
    public static final Color CARD_BG   = Color.WHITE;
    public static final Color BORDER    = new Color(0xDCE3EF);
    public static final Color TXT       = new Color(0x13203D);
    public static final Color TXT_SEC   = new Color(0x58698A);
    public static final Color TXT_MUTED = new Color(0x97A3BA);
    public static final Color TRACK     = new Color(0xE4E9F2);

    // ── Status colours (as specified for the dashboard) ─────────────────
    public static final Color GREEN  = new Color(0x16A34A);   // available / success
    public static final Color BLUE   = new Color(0x2563EB);   // active / washing
    public static final Color ORANGE = new Color(0xEA7A0A);   // drying
    public static final Color PURPLE = new Color(0x7C3AED);   // payment
    public static final Color RED    = new Color(0xDC2626);   // error / failure
    public static final Color YELLOW = new Color(0xD99A00);   // waiting / warning
    public static final Color TEAL   = new Color(0x0E8F9E);

    public static final Color GREEN_BG  = new Color(0xE6F7EC);
    public static final Color BLUE_BG   = new Color(0xE8F0FE);
    public static final Color ORANGE_BG = new Color(0xFFF1E0);
    public static final Color PURPLE_BG = new Color(0xF1EAFE);
    public static final Color RED_BG    = new Color(0xFDEAEA);
    public static final Color YELLOW_BG = new Color(0xFFF6D9);

    // ── Terminal ────────────────────────────────────────────────────────
    public static final Color TERM_BG     = new Color(0x0A1124);
    public static final Color TERM_HEAD   = new Color(0x111B33);
    public static final Color TERM_TIME   = new Color(0x5F6F93);
    public static final Color TERM_THREAD = new Color(0x67E8F9);
    public static final Color TERM_OK     = new Color(0x4ADE80);
    public static final Color TERM_INFO   = new Color(0x8DBBFF);
    public static final Color TERM_WAIT   = new Color(0xFACC15);
    public static final Color TERM_WARN   = new Color(0xFB923C);
    public static final Color TERM_ERR    = new Color(0xF87171);

    // ── Fonts ───────────────────────────────────────────────────────────
    private static final Set<String> FAMILIES = new HashSet<>(Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
    private static final String SANS = pick(System.getProperty("laundry.font", "Segoe UI"), "Segoe UI", "SF Pro Text", "Helvetica Neue", "Inter", "Roboto",
            "Ubuntu", "Noto Sans", "DejaVu Sans", Font.SANS_SERIF);
    private static final String MONO = pick("JetBrains Mono", "Cascadia Mono", "Consolas", "Menlo",
            "DejaVu Sans Mono", Font.MONOSPACED);

    private static String pick(String... names) {
        for (String n : names) if (FAMILIES.contains(n)) return n;
        return names[names.length - 1];
    }

    public static Font font(int style, float size) { return new Font(SANS, style, 1).deriveFont(style, size); }
    public static Font mono(int style, float size) { return new Font(MONO, style, 1).deriveFont(style, size); }

    // ── Helpers ─────────────────────────────────────────────────────────
    /** Test hook: lets a layout audit see every string that is drawn. Null in normal use. */
    public interface TextProbe {
        void text(Graphics2D g, String s, float x, float y);
        default void bar(Graphics2D g, float x, float y, float w, float h) {}
    }
    public static volatile TextProbe probe;

    private static void draw(Graphics2D g, String s, float x, float y) {
        TextProbe p = probe;
        if (p != null) p.text(g, s, x, y);
        g.drawString(s, x, y);
    }

    public static Graphics2D quality(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return g2;
    }

    public static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a))); }

    public static Color mix(Color a, Color b, float t) {
        t = Math.max(0, Math.min(1, t));
        return new Color(
                Math.round(a.getRed()   + (b.getRed()   - a.getRed())   * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue()  + (b.getBlue()  - a.getBlue())  * t));
    }

    /** Soft drop shadow under a rounded rectangle. */
    public static void shadow(Graphics2D g, float x, float y, float w, float h, float r) {
        for (int i = 5; i >= 1; i--) {
            g.setColor(new Color(16, 32, 70, 5 + (6 - i)));
            g.fill(new RoundRectangle2D.Float(x - i + 1, y - i + 3, w + 2 * i - 2, h + 2 * i - 2, r + i, r + i));
        }
    }

    public static void card(Graphics2D g, float x, float y, float w, float h, float r, Color fill, Color border) {
        shadow(g, x, y, w, h, r);
        RoundRectangle2D rr = new RoundRectangle2D.Float(x, y, w - 1, h - 1, r, r);
        g.setColor(fill);
        g.fill(rr);
        if (border != null) { g.setColor(border); g.setStroke(new BasicStroke(1f)); g.draw(rr); }
    }

    public static int textWidth(Graphics2D g, Font f, String s) { return g.getFontMetrics(f).stringWidth(s); }

    public static void text(Graphics2D g, String s, float x, float y, Font f, Color c) {
        g.setFont(f); g.setColor(c); draw(g, s, x, y);
    }

    public static void textCentered(Graphics2D g, String s, float cx, float baseline, Font f, Color c) {
        g.setFont(f); g.setColor(c);
        draw(g, s, cx - g.getFontMetrics().stringWidth(s) / 2f, baseline);
    }

    public static void textRight(Graphics2D g, String s, float right, float baseline, Font f, Color c) {
        g.setFont(f); g.setColor(c);
        draw(g, s, right - g.getFontMetrics().stringWidth(s), baseline);
    }

    /** Shortens text with an ellipsis so it fits {@code maxW} pixels. */
    public static String fit(Graphics2D g, Font f, String s, int maxW) {
        FontMetrics fm = g.getFontMetrics(f);
        if (fm.stringWidth(s) <= maxW) return s;
        String e = "…";
        int n = s.length();
        while (n > 1 && fm.stringWidth(s.substring(0, n) + e) > maxW) n--;
        return s.substring(0, n) + e;
    }

    /** Returns the first text that fits {@code maxW} at font {@code f}; if none does, the last one is cut with an ellipsis. */
    public static String fitAlt(Graphics2D g, Font f, int maxW, String... options) {
        FontMetrics fm = g.getFontMetrics(f);
        for (String o : options) if (fm.stringWidth(o) <= maxW) return o;
        return fit(g, f, options[options.length - 1], maxW);
    }

    /** Draws a rounded status pill with optional leading dot. Returns the pill width. */
    public static int pill(Graphics2D g, String text, float x, float y, Font f, Color fg, Color bg, boolean dot) {
        FontMetrics fm = g.getFontMetrics(f);
        int padX = 9, h = fm.getHeight() + 4;
        int dotW = dot ? 12 : 0;
        int w = fm.stringWidth(text) + padX * 2 + dotW;
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, h, h));
        if (dot) { g.setColor(fg); g.fillOval(Math.round(x + padX), Math.round(y + h / 2f - 3), 6, 6); }
        g.setFont(f); g.setColor(fg);
        draw(g, text, x + padX + dotW, y + (h + fm.getAscent() - fm.getDescent()) / 2f);
        return w;
    }

    /** Rounded horizontal progress bar. */
    public static void bar(Graphics2D g, float x, float y, float w, float h, double frac, Color fill, Color track) {
        TextProbe p = probe;
        if (p != null) p.bar(g, x, y, w, h);
        g.setColor(track);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, h, h));
        float fw = (float) Math.max(0, Math.min(1, frac)) * w;
        if (fw > 0) {
            g.setColor(fill);
            g.fill(new RoundRectangle2D.Float(x, y, Math.max(h, fw), h, h, h));
        }
    }

    /** Slow oscillation 0..1 used for pulsing effects. */
    public static float pulse(double periodSec) {
        double t = (System.nanoTime() / 1e9) / periodSec;
        return (float) (0.5 + 0.5 * Math.sin(t * 2 * Math.PI));
    }

    public static double seconds() { return System.nanoTime() / 1e9; }

    public static String customerId(int id) { return id < 0 ? "—" : String.format("C%02d", id); }
}
