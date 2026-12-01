package com.assignment.laundry.gui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/** Summary tile for the top of the dashboard: icon, caps title, big animated number, caption and optional ratio bar. */
public class StatCard extends JComponent {

    private final String title;
    private final Icons.Kind icon;
    private final Color accent, accentBg;

    private String caption = "";
    private String suffix  = "";            // e.g. " / 6"
    private int    target, shown;
    private String textValue;               // non-numeric override
    private double ratio = -1;
    private final Timer tween;

    public StatCard(String title, Icons.Kind icon, Color accent, Color accentBg) {
        this.title = title; this.icon = icon; this.accent = accent; this.accentBg = accentBg;
        setPreferredSize(new Dimension(190, 94));
        // number counts up/down smoothly instead of jumping
        tween = new Timer(25, e -> {
            int d = target - shown;
            if (d == 0) { ((Timer) e.getSource()).stop(); return; }
            shown += Math.abs(d) <= 2 ? d : d / 3;
            repaint();
        });
    }

    public void setValue(int v, String suffix) {
        this.textValue = null;
        this.suffix = suffix;
        if (v != target) { target = v; if (!tween.isRunning()) tween.start(); } else repaint();
    }
    public void setText(String t, String suffix) { this.textValue = t; this.suffix = suffix; repaint(); }
    public void setCaption(String c) { if (!c.equals(caption)) { caption = c; repaint(); } }
    public void setRatio(double r)   { if (Math.abs(r - ratio) > 0.001) { ratio = r; repaint(); } }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.quality(g);
        int w = getWidth() - 4, h = getHeight() - 6;
        Theme.card(g2, 1, 1, w, h, 16, Theme.CARD_BG, Theme.BORDER);

        // icon badge
        g2.setColor(accentBg);
        g2.fill(new RoundRectangle2D.Float(12, 14, 38, 38, 12, 12));
        Icons.paint(g2, icon, 20, 22, 22, accent);

        Theme.text(g2, Theme.fitAlt(g2, Theme.font(Font.BOLD, 9.5f), w - 66, title, title.contains(" ") ? title.substring(title.indexOf(' ') + 1) : title), 58, 24, Theme.font(Font.BOLD, 9.5f), Theme.TXT_SEC);
        String val = textValue != null ? textValue : String.valueOf(shown);
        Font big = Theme.font(Font.BOLD, 27f);
        Theme.text(g2, val, 58, 50, big, Theme.TXT);
        if (!suffix.isEmpty()) Theme.text(g2, suffix, 58 + Theme.textWidth(g2, big, val) + 3, 50, Theme.font(Font.BOLD, 14f), Theme.TXT_MUTED);
        Theme.text(g2, Theme.fitAlt(g2, Theme.font(Font.PLAIN, 10f), w - 66, caption, caption.replace("Currently in system", "In system").replace("Customers served", "Served")), 58, 66, Theme.font(Font.PLAIN, 10f), accent);

        if (ratio >= 0) Theme.bar(g2, 14, h - 11, w - 26, 5, ratio, accent, Theme.TRACK);   // sits well below the caption (baseline 65)
        g2.dispose();
    }
}
