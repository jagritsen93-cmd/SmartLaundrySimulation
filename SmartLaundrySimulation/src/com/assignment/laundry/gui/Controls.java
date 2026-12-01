package com.assignment.laundry.gui;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

/** Small custom controls shared by the pages: filter chip, search field, number stepper, on/off switch. */
public final class Controls {

    private Controls() {}

    /** Toggle pill used for filters. */
    public static class Chip extends JToggleButton {
        private final Color color;
        public Chip(String text, Color color) {
            super(text);
            this.color = color;
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setFont(Theme.font(Font.BOLD, 11.5f));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(Theme.textWidth(Theme.quality(new java.awt.image.BufferedImage(1, 1, 1).getGraphics()), getFont(), text) + 30, 30));
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth(), h = getHeight();
            boolean on = isSelected();
            g2.setColor(on ? color : Color.WHITE);
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, h, h));
            g2.setColor(on ? color : Theme.BORDER);
            g2.draw(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, h, h));
            Theme.textCentered(g2, getText(), w / 2f, h / 2f + 4.2f, getFont(), on ? Color.WHITE : Theme.TXT_SEC);
            g2.dispose();
        }
    }

    /** Rounded search box with magnifier icon and placeholder text. */
    public static class SearchField extends JTextField {
        private final String placeholder;
        public SearchField(String placeholder, int width) {
            this.placeholder = placeholder;
            setOpaque(false);
            setFont(Theme.font(Font.PLAIN, 12.5f));
            setForeground(Theme.TXT);
            setCaretColor(Theme.BLUE);
            setBorder(BorderFactory.createEmptyBorder(0, 36, 0, 12));
            setPreferredSize(new Dimension(width, 34));
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth(), h = getHeight();
            g2.setColor(Color.WHITE); g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 14, 14));
            g2.setColor(isFocusOwner() ? Theme.BLUE : Theme.BORDER);
            g2.setStroke(new BasicStroke(isFocusOwner() ? 1.6f : 1f));
            g2.draw(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 14, 14));
            Icons.paint(g2, Icons.Kind.SEARCH, 11, (h - 16) / 2f, 16, Theme.TXT_MUTED);
            if (getText().isEmpty()) Theme.text(g2, placeholder, 36, h / 2f + 4.2f, Theme.font(Font.PLAIN, 12.5f), Theme.TXT_MUTED);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** "label ........ [ - 6 + ]" row. Click - / + or use the mouse wheel. Can be locked (shows a padlock). */
    public static class Stepper extends JComponent {
        private final String label, unit, hint;
        private final double min, max, step;
        private final int decimals;
        private double value;
        private boolean locked;
        private Consumer<Double> onChange = v -> {};

        public Stepper(String label, String unit, double min, double max, double step, int decimals, double value, String hint) {
            this.label = label; this.unit = unit; this.min = min; this.max = max; this.step = step;
            this.decimals = decimals; this.value = value; this.hint = hint;
            setPreferredSize(new Dimension(300, 42));
            MouseAdapter m = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    if (locked) return;
                    int bx = getWidth() - 150;
                    if (e.getX() >= bx && e.getX() < bx + 34) change(-step);
                    else if (e.getX() >= getWidth() - 34) change(step);
                }
                @Override public void mouseWheelMoved(MouseWheelEvent e) { if (!locked) change(-e.getWheelRotation() * step); }
            };
            addMouseListener(m); addMouseWheelListener(m);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        private void change(double d) {
            double nv = Math.max(min, Math.min(max, Math.round((value + d) / step * 1000) / 1000.0 * step));
            nv = Math.round(nv * 1000) / 1000.0;
            if (nv != value) { value = nv; repaint(); onChange.accept(value); }
        }

        public double value()                     { return value; }
        public void setValue(double v)            { value = Math.max(min, Math.min(max, v)); repaint(); }
        public void setLocked(boolean l)          { if (locked != l) { locked = l; setCursor(Cursor.getPredefinedCursor(l ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR)); repaint(); } }
        public void onChange(Consumer<Double> c)  { this.onChange = c; }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth(), h = getHeight();
            int room = Math.max(40, w - 150 - 14);
            Theme.text(g2, Theme.fit(g2, Theme.font(Font.BOLD, 12.5f), label, room), 0, h / 2f - 1, Theme.font(Font.BOLD, 12.5f), locked ? Theme.TXT_SEC : Theme.TXT);
            if (!hint.isEmpty()) Theme.text(g2, Theme.fit(g2, Theme.font(Font.PLAIN, 10f), hint, room), 0, h / 2f + 13, Theme.font(Font.PLAIN, 10f), Theme.TXT_MUTED);
            int bx = w - 150, by = (h - 32) / 2;
            g2.setColor(locked ? new Color(0xF1F4F9) : Color.WHITE);
            g2.fill(new RoundRectangle2D.Float(bx, by, 149, 32, 12, 12));
            g2.setColor(Theme.BORDER); g2.draw(new RoundRectangle2D.Float(bx, by, 149, 32, 12, 12));
            String v = decimals == 0 ? String.valueOf((long) value) : String.format("%." + decimals + "f", value);
            String txt = v + (unit.isEmpty() ? "" : " " + unit);
            if (locked) {
                Theme.textCentered(g2, txt, bx + 62, by + 21, Theme.font(Font.BOLD, 12.5f), Theme.TXT_SEC);
                Icons.paint(g2, Icons.Kind.LOCK, bx + 149 - 28, by + 8, 15, Theme.TXT_MUTED);
            } else {
                Theme.textCentered(g2, "−", bx + 17, by + 22, Theme.font(Font.BOLD, 17f), value <= min ? Theme.TXT_MUTED : Theme.BLUE);
                Theme.textCentered(g2, "+", bx + 149 - 17, by + 22, Theme.font(Font.BOLD, 17f), value >= max ? Theme.TXT_MUTED : Theme.BLUE);
                Theme.textCentered(g2, txt, bx + 74.5f, by + 21, Theme.font(Font.BOLD, 12.5f), Theme.TXT);
                g2.setColor(Theme.BORDER); g2.drawLine(bx + 34, by + 6, bx + 34, by + 26); g2.drawLine(bx + 115, by + 6, bx + 115, by + 26);
            }
            g2.dispose();
        }
    }

    /** On/off switch with a label. */
    public static class Toggle extends JComponent {
        private final String label, hint;
        private boolean on, locked;
        public Toggle(String label, String hint, boolean on) {
            this.label = label; this.hint = hint; this.on = on;
            setPreferredSize(new Dimension(300, 42));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() { @Override public void mousePressed(MouseEvent e) { if (!locked) { Toggle.this.on = !Toggle.this.on; repaint(); } } });
        }
        public boolean isOn()           { return on; }
        public void setOn(boolean b)    { on = b; repaint(); }
        public void setLocked(boolean l){ locked = l; setCursor(Cursor.getPredefinedCursor(l ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR)); repaint(); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth(), h = getHeight();
            int room = Math.max(40, w - 50 - 14);
            Theme.text(g2, Theme.fit(g2, Theme.font(Font.BOLD, 12.5f), label, room), 0, h / 2f - 1, Theme.font(Font.BOLD, 12.5f), locked ? Theme.TXT_SEC : Theme.TXT);
            if (!hint.isEmpty()) Theme.text(g2, Theme.fit(g2, Theme.font(Font.PLAIN, 10f), hint, room), 0, h / 2f + 13, Theme.font(Font.PLAIN, 10f), Theme.TXT_MUTED);
            int sx = w - 50, sy = (h - 24) / 2;
            g2.setColor(locked ? new Color(0xD6DCE8) : on ? Theme.GREEN : new Color(0xB6C0D3));
            g2.fill(new RoundRectangle2D.Float(sx, sy, 48, 24, 24, 24));
            g2.setColor(Color.WHITE); g2.fillOval(on ? sx + 26 : sx + 2, sy + 2, 20, 20);
            g2.dispose();
        }
    }

    /** Thin rounded border helper for text-ish components. */
    public static class RoundBorder extends AbstractBorder {
        private final Color c; private final int r;
        public RoundBorder(Color c, int r) { this.c = c; this.r = r; }
        @Override public void paintBorder(Component comp, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = Theme.quality(g); g2.setColor(c); g2.draw(new RoundRectangle2D.Float(x, y, w - 1, h - 1, r, r)); g2.dispose();
        }
        @Override public Insets getBorderInsets(Component c) { return new Insets(6, 8, 6, 8); }
    }
}
