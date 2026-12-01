package com.assignment.laundry.gui;

import com.assignment.laundry.gui.AppModel.SimPage;
import com.assignment.laundry.gui.Charts.*;
import com.assignment.laundry.model.Machine;
import com.assignment.laundry.model.SimulationStats;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.simulation.Sample;
import com.assignment.laundry.util.SimClock;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** KPI tiles and charts. Every number comes from SimulationStats, the machines, or the once-per-second samples. */
public class StatisticsPage extends JPanel implements SimPage {

    private final KpiTile served  = new KpiTile("Total customers served", Theme.GREEN);
    private final KpiTile avgTotal = new KpiTile("Average total time", Theme.BLUE);
    private final KpiTile maxW    = new KpiTile("Maximum washers in use", Theme.BLUE);
    private final KpiTile maxD    = new KpiTile("Maximum dryers in use", Theme.ORANGE);
    private final KpiTile failW   = new KpiTile("Failed washes", Theme.RED);
    private final KpiTile failP   = new KpiTile("Failed payments", Theme.RED);
    private final KpiTile curWait = new KpiTile("Current waiting time", Theme.YELLOW);
    private final KpiTile simTime = new KpiTile("Simulation time", Theme.TEAL);
    private final KpiTile avgWash = new KpiTile("Average washing time", Theme.BLUE);
    private final KpiTile avgDry  = new KpiTile("Average drying time", Theme.ORANGE);
    private final KpiTile avgPay  = new KpiTile("Average payment time", Theme.PURPLE);
    private final KpiTile maxPQ   = new KpiTile("Maximum payment queue", Theme.PURPLE);
    private final KpiTile maxWQ   = new KpiTile("Maximum washing queue", Theme.YELLOW);
    private final KpiTile maxDQ   = new KpiTile("Maximum drying queue", Theme.YELLOW);

    private final LineChart servedChart = new LineChart(true);
    private final LineChart utilChart   = new LineChart(false);
    private final LineChart queueChart  = new LineChart(false);
    private final LineChart failChart   = new LineChart(false);
    private final StackedBar timeBar    = new StackedBar();
    private final BarList machineBars   = new BarList();

    public StatisticsPage(EventStore store) {
        setOpaque(false);
        setLayout(new BorderLayout());
        Ui.ScrollablePanel content = new Ui.ScrollablePanel(null);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        content.add(pageTitle("Statistics", "Live results calculated from the running simulation"));
        content.add(Box.createVerticalStrut(12));

        JPanel kpis = new Ui.FixedHeightPanel(new ResponsiveGrid(178, 78, 12));
        for (KpiTile k : new KpiTile[]{served, avgTotal, maxW, maxD, failW, failP, curWait, simTime,
                avgWash, avgDry, avgPay, maxPQ, maxWQ, maxDQ}) kpis.add(k);
        content.add(kpis);
        content.add(Box.createVerticalStrut(14));

        JPanel charts = new Ui.FixedHeightPanel(new ResponsiveGrid(400, 292, 14));
        charts.add(chartCard("CUSTOMERS SERVED OVER TIME", Theme.GREEN, servedChart));
        charts.add(chartCard("RESOURCE UTILISATION (% IN USE)", Theme.BLUE, utilChart));
        charts.add(chartCard("QUEUE SIZES OVER TIME", Theme.YELLOW, queueChart));
        charts.add(chartCard("AVERAGE CUSTOMER PROCESSING TIME", Theme.TEAL, timeBar));
        charts.add(chartCard("FAILURES AND RETRIES (CUMULATIVE)", Theme.RED, failChart));
        charts.add(chartCard("MACHINE UTILISATION (% OF TIME BUSY)", Theme.PURPLE, machineBars));
        content.add(charts);

        add(Ui.scroll(content), BorderLayout.CENTER);
    }

    static JComponent pageTitle(String title, String sub) {
        JComponent c = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = Theme.quality(g);
                Theme.text(g2, title, 2, 22, Theme.font(Font.BOLD, 20f), Theme.TXT);
                Theme.text(g2, sub, 2, 40, Theme.font(Font.PLAIN, 12f), Theme.TXT_SEC);
                g2.dispose();
            }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, 46); }
        };
        c.setPreferredSize(new Dimension(520, 46));
        c.setMinimumSize(new Dimension(300, 46));
        return c;
    }

    private static Card chartCard(String title, Color accent, JComponent chart) {
        Card c = new Card(title, accent);
        c.body().add(chart);
        return c;
    }

    @Override public void bind(LaundrySimulation sim) { refresh(sim); }

    @Override public void refresh(LaundrySimulation sim) {
        if (!isShowing() && sim.getState() == LaundrySimulation.State.IDLE) { /* still fill once so the page is never blank */ }
        SimulationStats st = sim.getStats();
        long now = sim.elapsedMs();
        int total = sim.getCustomers().size();

        served.set(st.getTotalServed() + " / " + total, "customers completed");
        avgTotal.set(sec(st.avgCompletionMs()), "arrival to exit");
        maxW.set(st.getMaxConcurrentWashers() + " / " + sim.getWasherService().getMachines().length, "at the same time");
        maxD.set(st.getMaxConcurrentDryers() + " / " + sim.getDryerService().getMachines().length, "at the same time");
        failW.set(String.valueOf(st.getTotalWasherFailures()), "each one retried");
        failP.set(String.valueOf(st.getTotalPayFailures()), "each one retried");
        long cw = Math.max(sim.getWasherService().getQueue().longestWaitMs(now),
                Math.max(sim.getDryerService().getQueue().longestWaitMs(now), sim.getPaymentService().getQueue().longestWaitMs(now)));
        curWait.set(String.format("%.1fs", cw / 1000.0), "longest wait right now");
        simTime.set(SimClock.mmss(now), sim.getState().name().toLowerCase());
        avgWash.set(sec(st.avgWashMs()), "wait " + sec(st.avgWashWaitMs()));
        avgDry.set(sec(st.avgDryMs()), "wait " + sec(st.avgDryWaitMs()));
        avgPay.set(sec(st.avgPayMs()), "wait " + sec(st.avgPayWaitMs()));
        maxPQ.set(String.valueOf(st.getMaxPaymentQueueLength()), "customers");
        maxWQ.set(String.valueOf(st.getMaxWashQueueLength()), "customers");
        maxDQ.set(String.valueOf(st.getMaxDryQueueLength()), "customers");

        // ── charts from the per-second samples ───────────────────────────
        List<Sample> ss = new ArrayList<>(sim.getSamples());
        int n = ss.size();
        long[] t = new long[n];
        double[] sv = new double[n], in = new double[n], wu = new double[n], du = new double[n], ku = new double[n],
                wq = new double[n], dq = new double[n], pq = new double[n], wf = new double[n], pf = new double[n];
        int nw = sim.getWasherService().getMachines().length, nd = sim.getDryerService().getMachines().length,
                nk = sim.getPaymentService().getKiosks().length;
        for (int i = 0; i < n; i++) {
            Sample s = ss.get(i);
            t[i] = s.tMs(); sv[i] = s.served(); in[i] = s.inLaundry();
            wu[i] = 100.0 * s.washersBusy() / nw; du[i] = 100.0 * s.dryersBusy() / nd; ku[i] = 100.0 * s.kiosksBusy() / nk;
            wq[i] = s.washQueue(); dq[i] = s.dryQueue(); pq[i] = s.payQueue();
            wf[i] = s.washFailures(); pf[i] = s.payFailures();
        }
        servedChart.set(t, List.of(new Series("Served", Theme.GREEN, sv), new Series("In laundry", Theme.YELLOW, in)), 0, "customers");
        utilChart.set(t, List.of(new Series("Washers", Theme.BLUE, wu), new Series("Dryers", Theme.ORANGE, du), new Series("Kiosks", Theme.PURPLE, ku)), 100, "%");
        queueChart.set(t, List.of(new Series("Washing", Theme.BLUE, wq), new Series("Drying", Theme.ORANGE, dq), new Series("Payment", Theme.PURPLE, pq)), 0, "customers");
        failChart.set(t, List.of(new Series("Washer failures", Theme.ORANGE, wf), new Series("Payment failures", Theme.RED, pf)), 0, "count");

        timeBar.set(List.of(
                new StackedBar.Seg("Wash wait", st.avgWashWaitMs(), new Color(0xFBBF24)),
                new StackedBar.Seg("Washing", st.avgWashMs(), Theme.BLUE),
                new StackedBar.Seg("Dry wait", st.avgDryWaitMs(), new Color(0xFDBA74)),
                new StackedBar.Seg("Drying", st.avgDryMs(), Theme.ORANGE),
                new StackedBar.Seg("Payment wait", st.avgPayWaitMs(), new Color(0xC4B5FD)),
                new StackedBar.Seg("Payment", st.avgPayMs(), Theme.PURPLE)));

        List<BarList.Bar> bars = new ArrayList<>();
        addBars(bars, sim.getWasherService().getMachines(), Theme.BLUE, now);
        addBars(bars, sim.getDryerService().getMachines(), Theme.ORANGE, now);
        addBars(bars, sim.getPaymentService().getKiosks(), Theme.PURPLE, now);
        machineBars.set(bars);
    }

    private static void addBars(List<BarList.Bar> out, Machine[] ms, Color c, long now) {
        for (Machine m : ms) {
            double f = now <= 0 ? 0 : Math.min(1, m.busyMs(now) / (double) now);
            out.add(new BarList.Bar(m.toString(), f, c, Math.round(f * 100) + "%"));
        }
    }

    private static String sec(double ms) { return String.format("%.1fs", ms / 1000.0); }
}
