import com.assignment.laundry.gui.*;
import com.assignment.laundry.gui.AppModel.*;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;

/** Draws every page at several sizes and reports text that overlaps other text or is cut off by its component. */
public class TextAudit {
    record T(String s, Rectangle2D r, Rectangle2D clip, String where) {}
    static AppShell d; static int W, H; static final List<T> seen = new ArrayList<>();
    static final Set<String> reported = new TreeSet<>();
    static String ctx = "";
    static final List<Rectangle2D> bars = new ArrayList<>();

    static void invalidateAll(Component c) { c.invalidate(); if (c instanceof Container k) for (Component ch : k.getComponents()) invalidateAll(ch); }
    static void layoutAll(Component c) { if (c instanceof Container k) { k.doLayout(); for (Component ch : k.getComponents()) layoutAll(ch); } }

    static void audit(String label, int[][] sizes) throws Exception {
        for (int[] sz : sizes) {
            SwingUtilities.invokeAndWait(() -> {
                W = sz[0]; H = sz[1]; d.setSize(W, H); for (int i = 0; i < 4; i++) { invalidateAll(d); layoutAll(d); }
                seen.clear();
                BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                bars.clear();
                Theme.probe = new Theme.TextProbe() {
                  public void bar(Graphics2D gg, float x, float y, float w2, float h2) { bars.add(gg.getTransform().createTransformedShape(new Rectangle2D.Float(x, y, w2, h2)).getBounds2D()); }
                  public void text(Graphics2D gg, String s, float x, float y) {
                    if (s.isBlank()) return;
                    FontMetrics fm = gg.getFontMetrics();
                    Rectangle2D r = new Rectangle2D.Float(x, y - fm.getAscent() + 2, fm.stringWidth(s), fm.getAscent() + fm.getDescent() - 4);
                    AffineTransform tr = gg.getTransform();
                    Rectangle2D dev = tr.createTransformedShape(r).getBounds2D();
                    Rectangle cb = gg.getClipBounds();
                    Rectangle2D clip = cb == null ? null : tr.createTransformedShape(cb).getBounds2D();
                    seen.add(new T(s, dev, clip, ""));
                  }
                };
                d.paint(g); g.dispose(); Theme.probe = null;
                for (T tt : seen) for (Rectangle2D br : bars) { Rectangle2D full = new Rectangle2D.Double(tt.r.getX(), tt.r.getY() - 2, tt.r.getWidth(), tt.r.getHeight() + 4); Rectangle2D in = full.createIntersection(br); if (in.getWidth() > 2 && in.getHeight() > 0.5) reported.add(String.format("TEXT-ON-BAR %-9s %-18s \"%s\"", sz[0] + "x" + sz[1], label, tt.s)); }
                for (int i = 0; i < seen.size(); i++) {
                    T a = seen.get(i);
                    boolean tall = sz[1] >= 1500;
                    if (a.s.endsWith("…") && sz[0] >= 1280 && !tall) reported.add(String.format("ELLIPSIS %-9s %-18s \"%s\"", sz[0] + "x" + sz[1], label, a.s));
                    if (a.clip != null && !tall && (a.r.getMaxX() > a.clip.getMaxX() + 1.5 || a.r.getMinX() < a.clip.getMinX() - 1.5))
                        reported.add(String.format("CUT-H    %-9s %-18s \"%s\"  (text %.0f..%.0f, box ends %.0f)", sz[0] + "x" + sz[1], label, a.s, a.r.getMinX(), a.r.getMaxX(), a.clip.getMaxX()));
                    if (a.clip != null && tall && (a.r.getMaxY() > a.clip.getMaxY() + 1.5 || a.r.getMinY() < a.clip.getMinY() - 1.5))
                        reported.add(String.format("CUT-V    %-9s %-18s \"%s\"  (text y %.0f..%.0f, box %.0f..%.0f)", sz[0] + "x" + sz[1], label, a.s, a.r.getMinY(), a.r.getMaxY(), a.clip.getMinY(), a.clip.getMaxY()));
                    for (int j = i + 1; j < seen.size(); j++) {
                        T b = seen.get(j);
                        if (a.s.equals(b.s) && a.r.equals(b.r)) continue;
                        Rectangle2D in = a.r.createIntersection(b.r);
                        if (in.getWidth() > 2 && in.getHeight() > 3)
                            reported.add(String.format("OVERLAP  %-8s %-12s \"%s\"  x  \"%s\"", sz[0] + "x" + sz[1], label, a.s, b.s));
                    }
                }
            });
        }
    }

    static void pages(String label, int[][] sizes) throws Exception {
        for (Page p : Page.values()) {
            SwingUtilities.invokeAndWait(() -> d.navigate(p));
            Thread.sleep(250);
            audit(label + "/" + p.name().toLowerCase(), sizes);
        }
        SwingUtilities.invokeAndWait(() -> d.navigate(Page.DASHBOARD));
    }

    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        int[][] sizes = {{1100, 680}, {1280, 720}, {1366, 768}, {1600, 900}, {1920, 1040}, {1300, 1800}, {1920, 1800}};
        boolean cong = a[0].equals("congested");
        SwingUtilities.invokeAndWait(() -> { d = new AppShell(); });
        if (cong) SwingUtilities.invokeAndWait(() -> d.selectMode(Mode.CONGESTED));
        Thread.sleep(300);
        audit("idle", sizes);
        SwingUtilities.invokeAndWait(() -> d.start());
        long t0 = System.currentTimeMillis();
        java.util.function.Consumer<Double> at = sec -> { try { long w = (long) (sec * 1000) - (System.currentTimeMillis() - t0); if (w > 0) Thread.sleep(w); } catch (Exception e) {} };
        if (!cong) {
            at.accept(5.0); audit("run5s", sizes);
            at.accept(8.0); SwingUtilities.invokeAndWait(() -> { d.injectWasherFailure(); d.injectPaymentFailure(); });
            Thread.sleep(300); audit("failures", sizes);
            Thread.sleep(1500); audit("retrying", sizes);
            at.accept(14.0); pages("run14s", sizes);
            SwingUtilities.invokeAndWait(() -> d.pauseResume()); Thread.sleep(300); audit("paused", sizes);
            SwingUtilities.invokeAndWait(() -> d.pauseResume());
        } else {
            at.accept(4.0); audit("armed", sizes);
            at.accept(16.0); audit("offline", sizes);
            at.accept(30.0); pages("offline30", sizes);
            at.accept(41.0); audit("ownercalled", sizes);
            at.accept(49.0); audit("resolved", sizes);
        }
        System.out.println("=== " + reported.size() + " findings");
        reported.forEach(System.out::println);
        System.exit(0);
    }
}
