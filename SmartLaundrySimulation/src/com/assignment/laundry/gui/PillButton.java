package com.assignment.laundry.gui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** Flat rounded button with a vector icon. Solid or outlined; dims itself when disabled. */
public class PillButton extends JButton {

    private final Icons.Kind icon;
    private Color base;
    private boolean outline;
    private boolean hover, pressed;
    private int radius = 12;

    public PillButton(String text, Icons.Kind icon, Color base) {
        super(text);
        this.icon = icon;
        this.base = base;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setFont(Theme.font(Font.BOLD, 12f));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(130, 38));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e)  { hover = true;  repaint(); }
            @Override public void mouseExited(MouseEvent e)   { hover = false; pressed = false; repaint(); }
            @Override public void mousePressed(MouseEvent e)  { pressed = true;  repaint(); }
            @Override public void mouseReleased(MouseEvent e) { pressed = false; repaint(); }
        });
    }

    public PillButton outline(boolean o) { this.outline = o; return this; }
    public PillButton radius(int r)      { this.radius = r; return this; }
    public void setBase(Color c)         { this.base = c; repaint(); }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Theme.quality(g);
        int w = getWidth(), h = getHeight();
        boolean on = isEnabled();
        Color fill, fg, line = null;
        if (outline) {
            fill = on ? (hover ? Theme.alpha(base, 40) : Theme.alpha(base, 18)) : Theme.alpha(Theme.ON_DARK_MUTED, 12);
            fg   = on ? base : Theme.alpha(Theme.ON_DARK_MUTED, 120);
            line = on ? Theme.alpha(base, 150) : Theme.alpha(Theme.ON_DARK_MUTED, 40);
        } else if (on) {
            fill = pressed ? Theme.mix(base, Color.BLACK, 0.18f) : hover ? Theme.mix(base, Color.WHITE, 0.14f) : base;
            fg = Color.WHITE;
        } else {
            fill = Theme.alpha(Theme.ON_DARK_MUTED, 30);
            fg   = Theme.alpha(Theme.ON_DARK_MUTED, 130);
        }
        RoundRectangle2D rr = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, radius, radius);
        g2.setColor(fill); g2.fill(rr);
        if (line != null) { g2.setColor(line); g2.setStroke(new BasicStroke(1f)); g2.draw(rr); }

        Font f = getFont();
        FontMetrics fm = g2.getFontMetrics(f);
        int tw = fm.stringWidth(getText());
        int iw = icon != null ? 16 : 0, gap = icon != null ? 7 : 0;
        float x = (w - (iw + gap + tw)) / 2f;
        if (icon != null) Icons.paint(g2, icon, x, (h - 16) / 2f, 16, fg);
        Theme.text(g2, getText(), x + iw + gap, (h + fm.getAscent() - fm.getDescent()) / 2f, f, fg);
        g2.dispose();
    }
}
