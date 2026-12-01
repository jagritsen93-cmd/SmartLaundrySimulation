package com.assignment.laundry.gui;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/** Small shared Swing helpers: scrolling panels, thin scroll bars. */
public final class Ui {

    private Ui() {}

    /** Panel that follows the viewport width (no horizontal scrolling) and fills the height when there is room. */
    public static class ScrollablePanel extends JPanel implements Scrollable {
        public ScrollablePanel(LayoutManager lm) { super(lm); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(60, r.height - 60); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport vp && vp.getHeight() > getPreferredSize().height;
        }
    }

    /**
     * Two-column layout for [left, right]: side by side when the width allows (right column fixed width and as tall
     * as the left one), stacked one under the other on narrow windows.
     */
    public static class SplitLayout implements LayoutManager {
        private final int breakpoint, gap;
        public SplitLayout(int breakpoint, int gap) { this.breakpoint = breakpoint; this.gap = gap; }
        private int rightWidth(int w) { return Math.max(400, Math.min(520, (int) (w * 0.32))); }
        @Override public void addLayoutComponent(String n, Component c) {}
        @Override public void removeLayoutComponent(Component c) {}
        @Override public Dimension minimumLayoutSize(Container p) { return new Dimension(600, preferredLayoutSize(p).height); }
        @Override public Dimension preferredLayoutSize(Container p) {
            int w = p.getWidth() > 0 ? p.getWidth() : 1400;
            Dimension l = p.getComponent(0).getPreferredSize(), r = p.getComponent(1).getPreferredSize();
            return new Dimension(w, w >= breakpoint ? Math.max(l.height, r.height) : l.height + gap + r.height);
        }
        @Override public void layoutContainer(Container p) {
            int w = p.getWidth(), h = p.getHeight();
            Component l = p.getComponent(0), r = p.getComponent(1);
            if (w >= breakpoint) {
                int rw = rightWidth(w);
                l.setBounds(0, 0, w - rw - gap, h);
                r.setBounds(w - rw, 0, rw, h);
            } else {
                int lh = l.getPreferredSize().height;
                l.setBounds(0, 0, w, lh);
                r.setBounds(0, lh + gap, w, r.getPreferredSize().height);
            }
        }
    }

    /** Lays children out in as many equal columns as fit (up to the child count); extra children wrap to a new row. */
    public static class WrapColumns implements LayoutManager {
        private final int minW, gap; private int lastCols = -1;
        public WrapColumns(int minW, int gap) { this.minW = minW; this.gap = gap; }
        private int cols(int w, int n) { return Math.max(1, Math.min(n, (w + gap) / (minW + gap))); }
        @Override public void addLayoutComponent(String n, Component c) {}
        @Override public void removeLayoutComponent(Component c) {}
        @Override public Dimension minimumLayoutSize(Container p) { return new Dimension(minW, preferredLayoutSize(p).height); }
        @Override public Dimension preferredLayoutSize(Container p) {
            int n = p.getComponentCount(), w = p.getWidth() > 0 ? p.getWidth() : n * (minW + gap);
            int c = cols(w, n), h = 0;
            for (int r = 0; r * c < n; r++) {
                int rh = 0;
                for (int i = r * c; i < Math.min(n, (r + 1) * c); i++) rh = Math.max(rh, p.getComponent(i).getPreferredSize().height);
                h += rh + (r > 0 ? gap : 0);
            }
            return new Dimension(minW, h);
        }
        @Override public void layoutContainer(Container p) {
            int n = p.getComponentCount(), w = p.getWidth();
            int c = cols(w, n), cw = (w - (c - 1) * gap) / c, y = 0;
            for (int r = 0; r * c < n; r++) {
                int rh = 0;
                for (int i = r * c; i < Math.min(n, (r + 1) * c); i++) rh = Math.max(rh, p.getComponent(i).getPreferredSize().height);
                for (int i = r * c; i < Math.min(n, (r + 1) * c); i++) p.getComponent(i).setBounds((i - r * c) * (cw + gap), y, cw, rh);
                y += rh + gap;
            }
            if (c != lastCols) { lastCols = c; SwingUtilities.invokeLater(p::revalidate); }
        }
    }

    /** Panel that never grows taller than its preferred height (so BoxLayout does not stretch grids). */
    public static class FixedHeightPanel extends JPanel {
        public FixedHeightPanel(LayoutManager lm) { super(lm); setOpaque(false); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        // GridBagLayout falls back to MINIMUM sizes when the window is narrower than the content, so the minimum height must be the real height
        @Override public Dimension getMinimumSize() { return new Dimension(100, getPreferredSize().height); }
    }

    public static JScrollPane scroll(Component c) {
        JScrollPane sp = new JScrollPane(c, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUI(new ThinScrollBarUI(false));
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(10, 10));
        sp.getVerticalScrollBar().setUnitIncrement(24);
        sp.setViewportBorder(null);
        return sp;
    }

    public static void styleDark(JScrollPane sp) {
        sp.getVerticalScrollBar().setBackground(Theme.TERM_BG);
        sp.getVerticalScrollBar().setOpaque(true);
        sp.getHorizontalScrollBar().setBackground(Theme.TERM_BG);
        sp.getVerticalScrollBar().setUI(new ThinScrollBarUI(true));
        sp.getHorizontalScrollBar().setUI(new ThinScrollBarUI(true));
    }

    static final class ThinScrollBarUI extends BasicScrollBarUI {
        private final boolean dark;
        ThinScrollBarUI(boolean dark) { this.dark = dark; }
        @Override protected JButton createDecreaseButton(int o) { return zero(); }
        @Override protected JButton createIncreaseButton(int o) { return zero(); }
        private JButton zero() { JButton b = new JButton(); b.setPreferredSize(new Dimension(0, 0)); return b; }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) {}
        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = Theme.quality(g);
            g2.setColor(dark ? new Color(255, 255, 255, 55) : new Color(80, 96, 130, 90));
            g2.fill(new RoundRectangle2D.Float(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8));
            g2.dispose();
        }
    }
}
