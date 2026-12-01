package com.assignment.laundry.gui;

import javax.swing.*;
import java.awt.*;

/** Compact statistic tile for the Statistics page. */
public class KpiTile extends JComponent {

    private final String label;
    private final Color accent;
    private String value = "—", sub = "";

    public KpiTile(String label, Color accent) {
        this.label = label; this.accent = accent;
        setPreferredSize(new Dimension(170, 78));
    }

    public void set(String value, String sub) {
        if (!value.equals(this.value) || !sub.equals(this.sub)) { this.value = value; this.sub = sub; repaint(); }
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.quality(g);
        int w = getWidth() - 4, h = getHeight() - 6;
        Theme.card(g2, 1, 1, w, h, 14, Theme.CARD_BG, Theme.BORDER);
        g2.setColor(accent);
        g2.fillRoundRect(1, 14, 4, h - 28, 4, 4);
        Theme.text(g2, Theme.fit(g2, Theme.font(Font.BOLD, 9f), label.toUpperCase(), w - 26), 16, 24, Theme.font(Font.BOLD, 9f), Theme.TXT_SEC);
        Theme.text(g2, value, 16, 50, Theme.font(Font.BOLD, 22f), Theme.TXT);
        if (!sub.isEmpty()) Theme.text(g2, Theme.fit(g2, Theme.font(Font.PLAIN, 10f), sub, w - 28), 16, 64, Theme.font(Font.PLAIN, 10f), Theme.TXT_MUTED);
        g2.dispose();
    }
}
