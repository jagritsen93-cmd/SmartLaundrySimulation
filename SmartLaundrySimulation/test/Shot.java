import com.assignment.laundry.gui.*;
import com.assignment.laundry.gui.AppModel.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/** Headless renderer. usage: Shot <mode> <speed> <w> <h> then pairs <seconds> <action> ... */
public class Shot {
    static AppShell d; static int W, H;
    static void layoutAll(Component c) {
        if (c instanceof Container k) { k.doLayout(); for (Component ch : k.getComponents()) layoutAll(ch); }
    }
    static void invalidateAll(Component c) { c.invalidate(); if (c instanceof Container k) for (Component ch : k.getComponents()) invalidateAll(ch); }
    static void relayout() { d.setSize(W, H); for (int i = 0; i < 4; i++) { invalidateAll(d); layoutAll(d); } }
    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        String mode = a[0]; com.assignment.laundry.config.SimulationConfig.SPEED = Double.parseDouble(a[1]);
        W = Integer.parseInt(a[2]); H = Integer.parseInt(a[3]);
        new File("/tmp/shots").mkdirs();
        SwingUtilities.invokeAndWait(() -> { d = new AppShell(); relayout(); });
        SwingUtilities.invokeAndWait(() -> { if (mode.equals("congested")) d.selectMode(Mode.CONGESTED); else if (mode.equals("custom")) d.selectMode(Mode.CUSTOM); relayout(); });
        Thread.sleep(300);
        shot("idle");
        if (!mode.equals("custom")) SwingUtilities.invokeAndWait(() -> d.start());
        long t0 = System.currentTimeMillis();
        for (int i = 4; i + 1 < a.length; i += 2) {
            long wait = (long) (Double.parseDouble(a[i]) * 1000) - (System.currentTimeMillis() - t0);
            if (wait > 0) Thread.sleep(wait);
            String act = a[i + 1];
            if (act.startsWith("page:")) { Page p = Page.valueOf(act.substring(5).toUpperCase()); SwingUtilities.invokeAndWait(() -> { d.navigate(p); relayout(); }); Thread.sleep(300); shot(act.replace(':', '_') + "_" + a[i]); }
            else if (act.equals("pause")) SwingUtilities.invokeAndWait(() -> d.pauseResume());
            else if (act.equals("washfail")) SwingUtilities.invokeAndWait(() -> System.out.println(d.injectWasherFailure()));
            else if (act.equals("payfail")) SwingUtilities.invokeAndWait(() -> System.out.println(d.injectPaymentFailure()));
            else if (act.equals("outage")) SwingUtilities.invokeAndWait(() -> System.out.println(d.triggerKioskOutage()));
            else if (act.equals("stop")) SwingUtilities.invokeAndWait(() -> d.stop());
            else shot(act + "_" + a[i]);
        }
        System.exit(0);
    }
    static void shot(String name) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            relayout();
            BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics(); d.paint(g); g.dispose();
            try { ImageIO.write(img, "png", new File("/tmp/shots/" + name + ".png")); } catch (Exception e) { e.printStackTrace(); }
        });
    }
}
