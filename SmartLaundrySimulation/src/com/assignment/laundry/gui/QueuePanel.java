package com.assignment.laundry.gui;

import com.assignment.laundry.model.WaitQueue;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** Queue monitor: who is waiting for a washer, a dryer and a payment kiosk right now. */
public class QueuePanel extends JPanel {

    private final Row wash = new Row("Washing Queue", "Waiting for a washer");
    private final Row dry  = new Row("Drying Queue", "Waiting for a dryer");
    private final Row pay  = new Row("Payment Queue", "Waiting for a kiosk");

    public QueuePanel() {
        setOpaque(false);
        setLayout(new GridLayout(3, 1, 0, 6));
        add(wash); add(dry); add(pay);
    }

    public void update(WaitQueue w, WaitQueue d, WaitQueue p, long now, boolean kiosksOffline) {
        wash.set(w.snapshot(), w.peak(), Theme.YELLOW, false);
        dry.set(d.snapshot(), d.peak(), Theme.YELLOW, false);
        pay.set(p.snapshot(), p.peak(), kiosksOffline ? Theme.RED : Theme.YELLOW, kiosksOffline);
    }

    public int total() { return wash.size + dry.size + pay.size; }

    private static final class Row extends JComponent {
        final String name, hint;
        List<WaitQueue.Entry> entries = List.of();
        int size, peak; Color color = Theme.YELLOW; boolean alert;

        Row(String name, String hint) { this.name = name; this.hint = hint; setPreferredSize(new Dimension(300, 40)); }

        void set(List<WaitQueue.Entry> e, int peak, Color c, boolean alert) {
            if (e.size() == size && peak == this.peak && c == color && sameIds(e)) return;
            this.entries = e; this.size = e.size(); this.peak = peak; this.color = c; this.alert = alert; repaint();
        }
        private boolean sameIds(List<WaitQueue.Entry> e) {
            if (e.size() != entries.size()) return false;
            for (int i = 0; i < e.size(); i++) if (e.get(i).customerId() != entries.get(i).customerId()) return false;
            return true;
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth(), h = getHeight();
            Color tint = alert ? Theme.RED_BG : new Color(0xFAFBFE);
            g2.setColor(tint);
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 12, 12));
            g2.setColor(alert ? Theme.alpha(Theme.RED, 110) : Theme.BORDER);
            g2.draw(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 12, 12));

            Theme.text(g2, name, 12, 17, Theme.font(Font.BOLD, 12f), Theme.TXT);
            Color cc = size == 0 ? Theme.TXT_MUTED : (alert ? Theme.RED : new Color(0x9A6B00));
            Theme.text(g2, size + (size == 1 ? " customer" : " customers"), 12, 32, Theme.font(Font.BOLD, 11f), cc);

            int x0 = 142, chipW = 38, gap = 5;
            int fit = Math.max(1, (w - x0 - 12 + gap) / (chipW + gap));
            boolean more = size > fit;
            int show = more ? fit - 1 : size;
            if (size == 0) {
                Theme.text(g2, "Queue empty", x0, h / 2f + 4, Theme.font(Font.PLAIN, 11f), Theme.TXT_MUTED);
            }
            for (int i = 0; i < show; i++) {
                float x = x0 + i * (chipW + gap);
                g2.setColor(alert ? Theme.alpha(Theme.RED, 28) : Theme.YELLOW_BG);
                g2.fill(new RoundRectangle2D.Float(x, h / 2f - 11, chipW, 22, 11, 11));
                g2.setColor(Theme.alpha(color, 120));
                g2.draw(new RoundRectangle2D.Float(x, h / 2f - 11, chipW, 22, 11, 11));
                Theme.textCentered(g2, Theme.customerId(entries.get(i).customerId()), x + chipW / 2f, h / 2f + 4,
                        Theme.font(Font.BOLD, 10.5f), alert ? Theme.RED : new Color(0x8A5E00));
            }
            if (more) {
                float x = x0 + show * (chipW + gap);
                g2.setColor(Theme.alpha(color, 40));
                g2.fill(new RoundRectangle2D.Float(x, h / 2f - 11, chipW, 22, 11, 11));
                Theme.textCentered(g2, "+" + (size - show), x + chipW / 2f, h / 2f + 4, Theme.font(Font.BOLD, 10.5f), color);
            }
            g2.dispose();
        }
    }
}
