package com.assignment.laundry.gui;

import javax.swing.*;
import java.awt.*;

/** White rounded panel with a soft shadow and a title row (accent mark, caps title, right-hand meta text). */
public class Card extends JPanel {

    private final Header header;
    private final JPanel body = new JPanel(new BorderLayout());
    private final boolean dark;

    public Card(String title, Color accent) { this(title, accent, false); }

    public Card(String title, Color accent, boolean dark) {
        this.dark = dark;
        setOpaque(false);
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(11, 15, 12, 15));
        header = new Header(title, accent, dark);
        body.setOpaque(false);
        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
    }

    public JPanel body() { return body; }

    public void setTitle(String t)            { header.title = t; header.repaint(); }
    public void setMeta(String m, Color c)    { if (!m.equals(header.meta) || c != header.metaColor) { header.meta = m; header.metaColor = c; header.repaint(); } }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.quality(g);
        int w = getWidth() - 4, h = getHeight() - 6;
        if (dark) Theme.card(g2, 1, 1, w, h, 16, Theme.TERM_BG, Theme.NAVY_700);
        else      Theme.card(g2, 1, 1, w, h, 16, Theme.CARD_BG, Theme.BORDER);
        g2.dispose();
    }

    @Override public Dimension getMinimumSize() { return new Dimension(120, getPreferredSize().height); }

    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }

    private static final class Header extends JComponent {
        String title, meta = "";
        Color accent, metaColor = Theme.TXT_SEC;
        final boolean dark;
        Header(String title, Color accent, boolean dark) { this.title = title; this.accent = accent; this.dark = dark; }
        @Override public Dimension getPreferredSize() { return new Dimension(100, 22); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            g2.setColor(accent);
            g2.fillRoundRect(0, 3, 4, 15, 4, 4);
            Font f = Theme.font(Font.BOLD, 12.5f);
            Theme.text(g2, Theme.fit(g2, f, title, Math.max(40, getWidth() - 16)), 12, 15, f, dark ? Theme.ON_DARK : Theme.TXT);
            if (!meta.isEmpty()) {
                Font mf = Theme.font(Font.BOLD, 11.5f);
                int room = getWidth() - 12 - Math.min(getWidth() - 16, Theme.textWidth(g2, Theme.font(Font.BOLD, 12.5f), title)) - 16;
                if (room > 50) Theme.textRight(g2, Theme.fit(g2, mf, meta, room), getWidth(), 15, mf, metaColor);
            }
            g2.dispose();
        }
    }
}
