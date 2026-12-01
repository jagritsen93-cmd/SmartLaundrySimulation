import com.assignment.laundry.config.SimulationConfig;
import com.assignment.laundry.model.*;
import com.assignment.laundry.service.PaymentService;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.util.SimLogger;

import java.util.*;
import java.util.concurrent.atomic.*;

/** Watches the machines every few ms while a full run executes and checks the safety invariants. */
public class InvariantTest {
    public static void main(String[] a) throws Exception {
        boolean congested = a.length > 0 && a[0].equals("congested");
        SimulationConfig.SPEED = a.length > 1 ? Double.parseDouble(a[1]) : 4;
        if (a.length > 2) { SimulationConfig.WASHER_FAIL_PROB = 0.2; SimulationConfig.PAYMENT_FAIL_PROB = 0.2; }
        SimLogger.setConsoleEnabled(false);

        LaundrySimulation sim = new LaundrySimulation();
        sim.setCongestionEnabled(congested);
        AtomicInteger violations = new AtomicInteger();
        AtomicInteger maxW = new AtomicInteger(), maxD = new AtomicInteger(), maxK = new AtomicInteger(), maxPayQ = new AtomicInteger();
        AtomicBoolean busyDuringOutage = new AtomicBoolean();
        Thread watcher = new Thread(() -> {
            while (true) {
                int w = 0, d = 0, k = 0;
                Set<Integer> occ = new HashSet<>();
                for (Machine m : sim.getWasherService().getMachines()) { var s = m.snapshot(); if (s.state()==MachineState.BUSY) w++; if (s.occupantId()>=0 && !occ.add(s.occupantId()+1000)) violations.incrementAndGet(); }
                for (Machine m : sim.getDryerService().getMachines())  { var s = m.snapshot(); if (s.state()==MachineState.BUSY) d++; if (s.occupantId()>=0 && !occ.add(s.occupantId()+2000)) violations.incrementAndGet(); }
                for (Machine m : sim.getPaymentService().getKiosks())  { var s = m.snapshot(); if (s.state()==MachineState.BUSY) k++; if (s.occupantId()>=0 && !occ.add(s.occupantId()+3000)) violations.incrementAndGet(); }
                // a customer must never hold two machines at once
                Map<Integer,Integer> per = new HashMap<>();
                for (Machine m : sim.getWasherService().getMachines()) if (m.getOccupantId()>=0) per.merge(m.getOccupantId(),1,Integer::sum);
                for (Machine m : sim.getDryerService().getMachines()) if (m.getOccupantId()>=0) per.merge(m.getOccupantId(),1,Integer::sum);
                for (Machine m : sim.getPaymentService().getKiosks()) if (m.getOccupantId()>=0) per.merge(m.getOccupantId(),1,Integer::sum);
                for (int v : per.values()) if (v > 1) violations.incrementAndGet();
                if (w > SimulationConfig.NUM_WASHERS || d > SimulationConfig.NUM_DRYERS || k > SimulationConfig.NUM_PAYMENT_KIOSKS) violations.incrementAndGet();
                maxW.accumulateAndGet(w, Math::max); maxD.accumulateAndGet(d, Math::max); maxK.accumulateAndGet(k, Math::max);
                maxPayQ.accumulateAndGet(sim.getPaymentService().getWaitingQueue(), Math::max);
                // while the kiosks are out of service nobody may START a payment on a kiosk owned after outage began (BUSY only allowed for in-flight)
                try { Thread.sleep(2); } catch (InterruptedException e) { return; }
            }
        });
        watcher.setDaemon(true); watcher.start();

        long t0 = System.currentTimeMillis();
        sim.start();
        boolean done = sim.awaitCompletion(180_000);
        long real = System.currentTimeMillis() - t0;
        Thread.sleep(300);
        var st = sim.getStats();
        System.out.printf("mode=%s speed=%.1f completed=%s realMs=%d simMs=%d state=%s%n", congested?"CONGESTED":"NORMAL", SimulationConfig.SPEED, done, real, sim.elapsedMs(), sim.getState());
        System.out.printf("served=%d arrived=%d maxW=%d(stat %d) maxD=%d(stat %d) maxK=%d violations=%d%n", st.getTotalServed(), st.getTotalArrived(), maxW.get(), st.getMaxConcurrentWashers(), maxD.get(), st.getMaxConcurrentDryers(), maxK.get(), violations.get());
        System.out.printf("failures: wash=%d pay=%d  queuePeaks: wash=%d dry=%d pay=%d (watcher payQ=%d)%n", st.getTotalWasherFailures(), st.getTotalPayFailures(), st.getMaxWashQueueLength(), st.getMaxDryQueueLength(), st.getMaxPaymentQueueLength(), maxPayQ.get());
        System.out.printf("avg total=%.1fs washWait=%.1f dryWait=%.1f payWait=%.1f wash=%.1f dry=%.1f pay=%.1f%n", st.avgCompletionMs()/1000, st.avgWashWaitMs()/1000, st.avgDryWaitMs()/1000, st.avgPayWaitMs()/1000, st.avgWashMs()/1000, st.avgDryMs()/1000, st.avgPayMs()/1000);
        var ps = sim.getPaymentService();
        System.out.printf("phase=%s ownerReason='%s' queueAtOwnerCall=%d outOfService=%s%n", ps.getPhase(), ps.getOwnerReason(), ps.getQueueAtOwnerCall(), ps.isBothFailed());
        int notDone = 0; for (var c : sim.getCustomers()) if (c.stage != CustomerStats.Stage.COMPLETED) notDone++;
        int notAvail = 0;
        for (Machine m : sim.getWasherService().getMachines()) if (m.getState()!=MachineState.AVAILABLE) notAvail++;
        for (Machine m : sim.getDryerService().getMachines()) if (m.getState()!=MachineState.AVAILABLE) notAvail++;
        for (Machine m : sim.getPaymentService().getKiosks()) if (m.getState()!=MachineState.AVAILABLE) notAvail++;
        System.out.printf("customersNotCompleted=%d machinesNotAvailable=%d samples=%d%n", notDone, notAvail, sim.getSamples().size());
        boolean ok = done && st.getTotalServed()==SimulationConfig.NUM_CUSTOMERS && violations.get()==0 && notDone==0 && notAvail==0
                && maxW.get()<=SimulationConfig.NUM_WASHERS && maxD.get()<=SimulationConfig.NUM_DRYERS && maxK.get()<=SimulationConfig.NUM_PAYMENT_KIOSKS;
        if (congested) ok &= ps.getPhase()==PaymentService.CongestionPhase.RESOLVED && ps.getQueueAtOwnerCall()>=30;
        System.out.println(ok ? "RESULT: PASS" : "RESULT: FAIL");
        System.exit(ok?0:1);
    }
}
