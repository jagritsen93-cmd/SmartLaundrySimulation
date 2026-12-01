package com.assignment.laundry.gui;

import com.assignment.laundry.gui.AppModel.Mode;
import com.assignment.laundry.gui.AppModel.SimPage;
import com.assignment.laundry.model.CustomerStats;
import com.assignment.laundry.model.Machine;
import com.assignment.laundry.model.MachineState;
import com.assignment.laundry.model.SimulationStats;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.simulation.LaundrySimulation.State;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** The main monitoring screen: summary cards, customer flow, machines, queues, live log, concurrency panel. */
public class DashboardPage extends JPanel implements SimPage {

    private final Supplier<Mode> mode;

    private final CongestionPanel congestion = new CongestionPanel();
    private final StatCard cTotal    = new StatCard("TOTAL CUSTOMERS", Icons.Kind.USERS,   Theme.BLUE,   Theme.BLUE_BG);
    private final StatCard cDone     = new StatCard("COMPLETED",       Icons.Kind.CHECK,   Theme.GREEN,  Theme.GREEN_BG);
    private final StatCard cInSystem = new StatCard("IN LAUNDRY",      Icons.Kind.QUEUE,   Theme.YELLOW, Theme.YELLOW_BG);
    private final StatCard cWashers  = new StatCard("ACTIVE WASHERS",  Icons.Kind.WASHER,  Theme.BLUE,   Theme.BLUE_BG);
    private final StatCard cDryers   = new StatCard("ACTIVE DRYERS",   Icons.Kind.DRYER,   Theme.ORANGE, Theme.ORANGE_BG);
    private final StatCard cKiosks   = new StatCard("PAYMENT KIOSKS",  Icons.Kind.CARD,    Theme.PURPLE, Theme.PURPLE_BG);

    private final FlowPanel flow = new FlowPanel();
    private final Card washCard  = new Card("WASHING MACHINES", Theme.BLUE);
    private final Card dryCard   = new Card("DRYERS", Theme.ORANGE);
    private final Card kioskCard = new Card("PAYMENT KIOSKS", Theme.PURPLE);
    private final Card queueCard = new Card("QUEUES", Theme.YELLOW);
    private final Card flowCard  = new Card("CUSTOMER FLOW", Theme.TEAL);
    private final Card logCard   = new Card("LIVE EVENT LOG", Theme.GREEN, true);
    private final Card concCard  = new Card("CONCURRENT ACTIVITY", Theme.BLUE);
    private final QueuePanel queues = new QueuePanel();
    private final ConcurrencyPanel conc = new ConcurrencyPanel();
    private final EventLogPane logPane;

    private final JPanel washGrid  = grid();
    private final JPanel dryGrid   = grid();
    private final JPanel kioskGrid = grid();
    private final List<MachinePanel> machinePanels = new ArrayList<>();

    public DashboardPage(EventStore store, Supplier<Mode> mode) {
        this.mode = mode;
        this.logPane = new EventLogPane(store, 500, true);
        setOpaque(false);
        setLayout(new BorderLayout());

        Ui.ScrollablePanel content = new Ui.ScrollablePanel(new GridBagLayout());
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));

        // row 0: congestion alert (hidden unless the scenario is selected / active)
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.gridwidth = 2; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1;
        gc.insets = new Insets(0, 0, 10, 0);
        content.add(congestion, gc);

        // row 1: six summary cards
        JPanel cards = new Ui.FixedHeightPanel(new ResponsiveGrid(158, 94, 12));
        for (StatCard c : new StatCard[]{cTotal, cDone, cInSystem, cWashers, cDryers, cKiosks}) cards.add(c);
        gc.gridy = 1; gc.insets = new Insets(0, 0, 10, 0);
        content.add(cards, gc);

        // row 2 left: flow, washers, dryers + kiosks, queues
        JPanel left = new JPanel(); left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        flowCard.body().add(flow);
        washCard.body().add(washGrid);
        dryCard.body().add(dryGrid);
        kioskCard.body().add(kioskGrid);
        queueCard.body().add(queues);
        JPanel mid = new JPanel(new GridBagLayout()); mid.setOpaque(false);
        GridBagConstraints mc = new GridBagConstraints();
        mc.fill = GridBagConstraints.BOTH; mc.weighty = 1;
        mc.gridx = 0; mc.weightx = 4; mc.insets = new Insets(0, 0, 0, 12); mid.add(dryCard, mc);
        mc.gridx = 1; mc.weightx = 2; mc.insets = new Insets(0, 0, 0, 0);  mid.add(kioskCard, mc);
        left.add(flowCard); left.add(Box.createVerticalStrut(10));
        left.add(washCard); left.add(Box.createVerticalStrut(10));
        left.add(mid);      left.add(Box.createVerticalStrut(10));
        left.add(queueCard);

        // row 2 right: live log (fills the height) + concurrency panel
        logCard.body().add(logPane);
        concCard.body().add(conc);
        JPanel right = new JPanel(new GridBagLayout()); right.setOpaque(false);
        GridBagConstraints rc = new GridBagConstraints();
        rc.gridx = 0; rc.fill = GridBagConstraints.BOTH; rc.weightx = 1;
        rc.gridy = 0; rc.weighty = 1; rc.insets = new Insets(0, 0, 10, 0);
        logCard.setPreferredSize(new Dimension(440, 330));
        right.add(logCard, rc);
        rc.gridy = 1; rc.weighty = 0; rc.insets = new Insets(0, 0, 0, 0);
        right.add(concCard, rc);

        // wide window: left | right side by side; narrow window: stacked (see Ui.SplitLayout)
        JPanel split = new JPanel(new Ui.SplitLayout(1180, 14));
        split.setOpaque(false);
        split.add(left); split.add(right);
        split.setMinimumSize(new Dimension(600, 300));
        gc.gridy = 2; gc.gridwidth = 2; gc.fill = GridBagConstraints.BOTH; gc.weighty = 1; gc.insets = new Insets(0, 0, 0, 0);
        content.add(split, gc);

        add(Ui.scroll(content), BorderLayout.CENTER);
    }

    private static JPanel grid() {
        JPanel p = new JPanel(new ResponsiveGrid(128, 158, 10));
        p.setOpaque(false);
        return p;
    }

    // ── SimPage ─────────────────────────────────────────────────────────
    @Override public void bind(LaundrySimulation sim) {
        machinePanels.clear();
        fill(washGrid,  sim.getWasherService().getMachines(), sim);
        fill(dryGrid,   sim.getDryerService().getMachines(), sim);
        fill(kioskGrid, sim.getPaymentService().getKiosks(), sim);
        washCard.setTitle("WASHING MACHINES (" + sim.getWasherService().getMachines().length + ")");
        dryCard.setTitle("DRYERS (" + sim.getDryerService().getMachines().length + ")");
        kioskCard.setTitle("PAYMENT KIOSKS (" + sim.getPaymentService().getKiosks().length + ")");
        flow.reset();
        revalidate(); repaint();
    }

    private void fill(JPanel grid, Machine[] ms, LaundrySimulation sim) {
        grid.removeAll();
        for (Machine m : ms) {
            MachinePanel mp = new MachinePanel(m, sim.getClock());
            machinePanels.add(mp);
            grid.add(mp);
        }
    }

    @Override public void refresh(LaundrySimulation sim) {
        SimulationStats st = sim.getStats();
        List<CustomerStats> cs = sim.getCustomers();
        int total = cs.size(), served = st.getTotalServed(), arrived = st.getTotalArrived();
        int inSystem = Math.max(0, arrived - served);

        cTotal.setValue(total, ""); cTotal.setCaption("Target"); cTotal.setRatio(total == 0 ? 0 : arrived / (double) total);
        cDone.setValue(served, "");  cDone.setCaption("Customers served");                  cDone.setRatio(total == 0 ? 0 : served / (double) total);
        cInSystem.setValue(inSystem, ""); cInSystem.setCaption("Currently in system");      cInSystem.setRatio(total == 0 ? 0 : inSystem / (double) total);

        Machine[] w = sim.getWasherService().getMachines(), d = sim.getDryerService().getMachines(), k = sim.getPaymentService().getKiosks();
        int bw = count(w, MachineState.BUSY), bd = count(d, MachineState.BUSY), bk = count(k, MachineState.BUSY);
        int offK = count(k, MachineState.OFFLINE);
        cWashers.setValue(bw, " / " + w.length); cWashers.setCaption("In use");  cWashers.setRatio(bw / (double) w.length);
        cDryers.setValue(bd, " / " + d.length);  cDryers.setCaption("In use");   cDryers.setRatio(bd / (double) d.length);
        cKiosks.setValue(bk, " / " + k.length);
        cKiosks.setCaption(offK > 0 ? offK + " OFFLINE" : "In use");
        cKiosks.setRatio(bk / (double) k.length);

        washCard.setMeta(bw + " washing · " + sim.getWasherService().getQueue().size() + " queued", Theme.BLUE);
        dryCard.setMeta(bd + " drying", Theme.ORANGE);
        kioskCard.setMeta(offK > 0 ? "OFFLINE" : bk + " active", offK > 0 ? Theme.RED : Theme.PURPLE);

        long now = sim.getClock().now();
        queues.update(sim.getWasherService().getQueue(), sim.getDryerService().getQueue(),
                sim.getPaymentService().getQueue(), now, sim.getPaymentService().isBothFailed());
        queueCard.setMeta(queues.total() + " waiting", new Color(0x9A6B00));

        flow.update(cs);
        conc.update(sim);
        congestion.update(sim, mode.get() == Mode.CONGESTED || sim.isCongestionEnabled());

        State s = sim.getState();
        logCard.setMeta(s == State.RUNNING ? "● LIVE" : s == State.PAUSED ? "PAUSED" : s == State.IDLE ? "waiting" : "ended",
                s == State.RUNNING ? Theme.TERM_OK : s == State.PAUSED ? Theme.TERM_WAIT : Theme.TERM_TIME);
        concCard.setMeta(s == State.RUNNING ? "real threads" : "", Theme.BLUE);
        for (MachinePanel mp : machinePanels) mp.repaint();
    }

    /** Light-weight repaint of moving parts (called by the ~30 fps animation timer). */
    public void animate() {
        for (MachinePanel mp : machinePanels) if (mp.needsAnimation()) mp.repaint();
        flow.repaint();
        if (congestion.isVisible()) congestion.repaint();
    }

    private static int count(Machine[] ms, MachineState s) {
        int n = 0;
        for (Machine m : ms) if (m.getState() == s) n++;
        return n;
    }
}
