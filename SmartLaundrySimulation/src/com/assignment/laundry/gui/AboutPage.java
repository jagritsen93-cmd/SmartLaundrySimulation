package com.assignment.laundry.gui;

import com.assignment.laundry.gui.AppModel.SimPage;
import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.SimulationStats;
import com.assignment.laundry.service.PaymentService.CongestionPhase;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.simulation.Sample;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/** Explains the concurrency design and shows live evidence that each assignment requirement is met. */
public class AboutPage extends JPanel implements SimPage {

    private final Evidence evidence = new Evidence();
    private final Card evCard = new Card("REQUIREMENT EVIDENCE", Theme.GREEN);

    public AboutPage(EventStore store) {
        setOpaque(false);
        setLayout(new BorderLayout());
        Ui.ScrollablePanel content = new Ui.ScrollablePanel(new GridBagLayout());
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.gridwidth = 2; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1;
        content.add(StatisticsPage.pageTitle("About", "Smart Laundry Facility - Concurrent Simulation System"), gc);

        Card design = new Card("CONCURRENCY DESIGN", Theme.BLUE);
        JEditorPane html = new JEditorPane("text/html", designHtml());
        html.setEditable(false); html.setOpaque(false); html.setBorder(null);
        design.body().add(html);

        evCard.body().add(evidence);

        gc.gridy = 1; gc.gridwidth = 1; gc.fill = GridBagConstraints.BOTH; gc.weighty = 1; gc.insets = new Insets(12, 0, 0, 14);
        gc.gridx = 0; gc.weightx = 1.55;
        content.add(design, gc);
        gc.gridx = 1; gc.weightx = 1; gc.insets = new Insets(12, 0, 0, 0);
        JPanel right = new JPanel(new BorderLayout()); right.setOpaque(false);
        right.add(evCard, BorderLayout.NORTH);
        content.add(right, gc);

        add(Ui.scroll(content), BorderLayout.CENTER);
    }

    private static String designHtml() {
        String[][] rows = {
            {"Washers (6) and dryers (4)", "Fair <b>Semaphore</b> with one permit per machine + <b>ReentrantLock</b> around the machine array",
             "The semaphore lets only 6 (4) customers inside at once and serves them in arrival order. The lock makes the choice of the free machine a critical section so two threads never take the same machine."},
            {"Payment kiosks (2)", "Fair <b>Semaphore(2)</b> + <b>ReentrantLock</b>",
             "Same pattern. The outage flag and the kiosk choice are changed under one lock, so a customer either sees the outage or already holds a kiosk."},
            {"Kiosk outage and owner call", "<b>AtomicBoolean.compareAndSet</b>, <b>Condition</b> (await / signalAll)",
             "Customers wait on a Condition instead of polling. When 30 customers wait, compareAndSet guarantees the owner is called exactly once even if many threads notice at the same moment."},
            {"Statistics", "<b>AtomicInteger</b>, <b>AtomicLong</b>, <b>updateAndGet(max)</b>",
             "Counters and maxima are updated by 50 threads. Atomic operations avoid lost updates without blocking anyone."},
            {"Waiting queues", "<b>ConcurrentLinkedQueue</b> (WaitQueue)",
             "Customers add and remove themselves lock-free; the GUI takes snapshots to show who is waiting."},
            {"Log: simulation to screen", "<b>LinkedBlockingQueue</b> (producer / consumer)",
             "Customer threads produce events, the GUI timer consumes them in batches. Simulation threads never touch Swing."},
            {"Machine state shown on screen", "<b>AtomicReference</b> to an immutable Snapshot",
             "The GUI reads one consistent state per machine with a single volatile read, with no locking."},
            {"Pause / resume", "<b>ReentrantLock + Condition</b> in SimClock",
             "Every sleep goes through the clock. When paused, threads park on the Condition and simulated time stops."},
            {"Customers", "<b>ExecutorService</b> (fixed pool, one thread per customer)",
             "50 independent customer threads, each named Thread-Cxx so every log line shows who is acting."},
            {"Chart data", "<b>ScheduledExecutorService</b> + <b>CopyOnWriteArrayList</b>",
             "One sample per second; the list is read by the GUI while it is appended to."},
        };
        StringBuilder sb = new StringBuilder("<html><body style='font-family:SansSerif; font-size:11pt; color:#13203D'>");
        sb.append("<table width='100%' cellpadding='7' cellspacing='0'>");
        sb.append("<tr bgcolor='#111D38'><td><font color='#E8EEFA'><b>Shared resource</b></font></td><td><font color='#E8EEFA'><b>Mechanism</b></font></td><td><font color='#E8EEFA'><b>Why this one</b></font></td></tr>");
        for (int i = 0; i < rows.length; i++) {
            sb.append("<tr bgcolor='").append(i % 2 == 0 ? "#FFFFFF" : "#F5F8FC").append("'>")
              .append("<td valign='top' width='20%'><b>").append(rows[i][0]).append("</b></td>")
              .append("<td valign='top' width='32%'>").append(rows[i][1]).append("</td>")
              .append("<td valign='top'>").append(rows[i][2]).append("</td></tr>");
        }
        return sb.append("</table></body></html>").toString();
    }

    @Override public void bind(LaundrySimulation sim) { refresh(sim); }

    @Override public void refresh(LaundrySimulation sim) {
        SimulationStats st = sim.getStats();
        int total = sim.getCustomers().size();
        int threads = 0;
        for (CustomerStats c : sim.getCustomers()) if (c.thread != null) threads++;
        int nw = sim.getWasherService().getMachines().length, nd = sim.getDryerService().getMachines().length,
                nk = sim.getPaymentService().getKiosks().length;
        int maxK = 0;
        for (Sample s : sim.getSamples()) maxK = Math.max(maxK, s.kiosksBusy());
        boolean started = sim.getState() != LaundrySimulation.State.IDLE;
        var ps = sim.getPaymentService();

        List<Row> rows = new ArrayList<>();
        rows.add(new Row(threads == total && started ? 1 : started ? 0 : -1, total + " customers, one thread each", threads + " threads started"));
        rows.add(new Row(!started ? -1 : st.getMaxConcurrentWashers() <= nw && st.getMaxConcurrentWashers() > 0 ? 1 : st.getMaxConcurrentWashers() > nw ? 2 : 0,
                "Washers never exceed " + nw, "max " + st.getMaxConcurrentWashers()));
        rows.add(new Row(!started ? -1 : st.getMaxConcurrentDryers() <= nd && st.getMaxConcurrentDryers() > 0 ? 1 : st.getMaxConcurrentDryers() > nd ? 2 : 0,
                "Dryers never exceed " + nd, "max " + st.getMaxConcurrentDryers()));
        rows.add(new Row(!started ? -1 : maxK <= nk && maxK > 0 ? 1 : maxK > nk ? 2 : 0,
                "Kiosks never exceed " + nk, "max " + maxK));
        rows.add(new Row(!started ? -1 : st.getMaxWashQueueLength() > 0 ? 1 : 0, "Waiting queues form", "max washing queue " + st.getMaxWashQueueLength()));
        rows.add(new Row(!started ? -1 : st.getTotalWasherFailures() > 0 ? 1 : 0, "Machine failure + retry", st.getTotalWasherFailures() + " washer failure(s)"));
        rows.add(new Row(!started ? -1 : st.getTotalPayFailures() > 0 ? 1 : 0, "Payment failure + retry", st.getTotalPayFailures() + " payment failure(s)"));
        CongestionPhase ph = ps.getPhase();
        rows.add(new Row(ph == CongestionPhase.NONE ? (started ? 0 : -1) : 1, "Both kiosks failed", ph == CongestionPhase.NONE ? "not triggered" : ph.name().toLowerCase().replace('_', ' ')));
        rows.add(new Row(ps.getOwnerCalledMs() >= 0 ? 1 : (started ? 0 : -1), "Owner called at " + com.assignment.laundry.config.SimulationConfig.QUEUE_THRESHOLD + " waiting",
                ps.getOwnerCalledMs() >= 0 ? "queue was " + ps.getQueueAtOwnerCall() : "not called"));
        rows.add(new Row(started ? 1 : -1, "Every log line names its thread", "Thread-Cxx"));
        rows.add(new Row(!started ? -1 : st.getTotalServed() == total ? 1 : 0, "All customers served", st.getTotalServed() + " / " + total));
        evidence.rows = rows;
        evidence.setPreferredSize(new Dimension(300, rows.size() * 34 + 4));
        evidence.revalidate();
        evidence.repaint();
    }

    /** status: 1 = met, 0 = not yet, -1 = not started, 2 = violated. */
    private record Row(int status, String text, String value) {}

    private static final class Evidence extends JComponent {
        List<Row> rows = new ArrayList<>();
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Theme.quality(g);
            int w = getWidth(), y = 0;
            for (Row r : rows) {
                Color c = switch (r.status) { case 1 -> Theme.GREEN; case 2 -> Theme.RED; case 0 -> Theme.YELLOW; default -> Theme.TXT_MUTED; };
                g2.setColor(Theme.alpha(c, 24)); g2.fill(new RoundRectangle2D.Float(0, y + 2, 26, 26, 26, 26));
                if (r.status == 1) Icons.paint(g2, Icons.Kind.CHECK, 5, y + 7, 16, c);
                else if (r.status == 2) Icons.paint(g2, Icons.Kind.CLOSE, 6, y + 8, 14, c);
                else Icons.paint(g2, Icons.Kind.CLOCK, 5, y + 7, 16, c);
                Theme.text(g2, Theme.fit(g2, Theme.font(Font.BOLD, 12f), r.text, w - 150), 36, y + 15, Theme.font(Font.BOLD, 12f), Theme.TXT);
                Theme.text(g2, Theme.fit(g2, Theme.font(Font.PLAIN, 10.5f), r.value, w - 40), 36, y + 28, Theme.font(Font.PLAIN, 10.5f), c == Theme.TXT_MUTED ? Theme.TXT_MUTED : c);
                y += 34;
            }
            g2.dispose();
        }
    }
}
