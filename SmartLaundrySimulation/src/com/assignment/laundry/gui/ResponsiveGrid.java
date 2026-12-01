package com.assignment.laundry.gui;

import javax.swing.*;
import java.awt.*;

/** Equal-size cell grid that picks the number of columns from the available width. */
public class ResponsiveGrid implements LayoutManager {

    private final int minCellW, cellH, gap;
    private int lastCols = -1;

    public ResponsiveGrid(int minCellW, int cellH, int gap) {
        this.minCellW = minCellW; this.cellH = cellH; this.gap = gap;
    }

    private int cols(int width, int n) {
        return Math.max(1, Math.min(Math.max(1, n), (width + gap) / (minCellW + gap)));
    }

    @Override public void addLayoutComponent(String name, Component comp) {}
    @Override public void removeLayoutComponent(Component comp) {}

    @Override public Dimension preferredLayoutSize(Container p) {
        int n = p.getComponentCount();
        Insets in = p.getInsets();
        int w = p.getWidth() > 0 ? p.getWidth() - in.left - in.right : n * (minCellW + gap);
        int c = cols(w, n);
        int rows = (int) Math.ceil(n / (double) c);
        return new Dimension(n * minCellW, in.top + in.bottom + rows * cellH + Math.max(0, rows - 1) * gap);
    }

    @Override public Dimension minimumLayoutSize(Container p) { return new Dimension(minCellW, preferredLayoutSize(p).height); }

    @Override public void layoutContainer(Container p) {
        int n = p.getComponentCount();
        Insets in = p.getInsets();
        int w = p.getWidth() - in.left - in.right;
        int c = cols(w, n);
        int cw = (w - (c - 1) * gap) / c;
        for (int i = 0; i < n; i++) {
            int r = i / c, col = i % c;
            p.getComponent(i).setBounds(in.left + col * (cw + gap), in.top + r * (cellH + gap), cw, cellH);
        }
        if (c != lastCols) {                     // rows changed -> parents must re-ask for our height
            lastCols = c;
            SwingUtilities.invokeLater(p::revalidate);
        }
    }
}
