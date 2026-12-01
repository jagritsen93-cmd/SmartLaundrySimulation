import com.assignment.laundry.config.SimulationConfig;
import com.assignment.laundry.model.*;
import com.assignment.laundry.simulation.LaundrySimulation;
import com.assignment.laundry.util.SimLogger;

public class PauseStopTest {
    public static void main(String[] a) throws Exception {
        SimulationConfig.SPEED = 2; SimLogger.setConsoleEnabled(false);
        LaundrySimulation sim = new LaundrySimulation();
        sim.start();
        Thread.sleep(4000);
        sim.pause();
        Thread.sleep(300);
        long t1 = sim.getClock().now(); int served1 = sim.getStats().getTotalServed();
        int[] prog1 = new int[6]; for (int i=0;i<6;i++) prog1[i]=sim.getWasherService().getMachines()[i].getProgress();
        Thread.sleep(3000);
        long t2 = sim.getClock().now();
        int[] prog2 = new int[6]; for (int i=0;i<6;i++) prog2[i]=sim.getWasherService().getMachines()[i].getProgress();
        boolean frozen = (t1 == t2) && java.util.Arrays.equals(prog1, prog2);
        System.out.println("paused: clock " + t1 + " -> " + t2 + " progress frozen=" + frozen + " state=" + sim.getState());
        sim.resume(); Thread.sleep(1500);
        long t3 = sim.getClock().now();
        System.out.println("resumed: clock advanced " + (t3 - t2) + " ms, state=" + sim.getState());
        sim.stop();
        Thread.sleep(800);
        int busy = 0;
        for (Machine m : sim.getWasherService().getMachines()) if (m.getState()==MachineState.BUSY) busy++;
        for (Machine m : sim.getDryerService().getMachines()) if (m.getState()==MachineState.BUSY) busy++;
        for (Machine m : sim.getPaymentService().getKiosks()) if (m.getState()==MachineState.BUSY) busy++;
        long alive = sim.getCustomers().stream().filter(c -> c.thread != null && c.thread.isAlive()).count();
        long stopped = sim.getCustomers().stream().filter(c -> c.stage == CustomerStats.Stage.STOPPED).count();
        long fz = sim.elapsedMs(); Thread.sleep(500);
        System.out.println("stopped: state=" + sim.getState() + " busyMachines=" + busy + " aliveThreads=" + alive + " stoppedCustomers=" + stopped + " elapsedFrozen=" + (fz==sim.elapsedMs()));
        boolean ok = frozen && t3 - t2 > 800 && busy == 0 && alive == 0;
        System.out.println(ok ? "RESULT: PASS" : "RESULT: FAIL"); System.exit(ok?0:1);
    }
}
