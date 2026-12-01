# Smart Laundry Facility - Concurrent Simulation System (v4)

Java 17+ / Swing. No external libraries.

## Run
* IntelliJ: open the folder, mark `src` as Sources Root (already set in the .iml), run `com.assignment.laundry.Main`.
* Command line: `./run.sh` (Linux/macOS) or `run.bat` (Windows).
* Console only (no GUI): `java -cp out com.assignment.laundry.Main --headless [--congested] [--speed=4]`

## Tests (no framework needed)
```
javac -d out $(find src -name '*.java') test/InvariantTest.java test/PauseStopTest.java
java -cp out InvariantTest normal 4        # watches every machine during a full run
java -cp out InvariantTest congested 4     # kiosk outage + owner call
java -cp out InvariantTest congested 8 stress   # same with 20% failure rates
java -cp out PauseStopTest                 # pause freezes time, stop releases everything
```
`InvariantTest` checks every few ms that never more than 6 washers / 4 dryers / 2 kiosks are busy, that no
customer holds two machines, and that at the end all 50 customers are served and all machines are free.

## Package map
| Package | Purpose |
|---|---|
| `config` | `SimulationConfig` - assignment values + validated custom values |
| `model` | `Machine` (atomic snapshot), `WaitQueue`, `CustomerStats`, `SimulationStats` |
| `service` | `MachinePool` (semaphore + lock), `WasherService`, `DryerService`, `PaymentService` (outage + owner) |
| `threads` | `CustomerThread` - one thread per customer |
| `simulation` | `LaundrySimulation` (start / pause / resume / stop), `Sample` |
| `util` | `SimClock` (pause-aware time), `SimLogger` + `SimEvent` (thread-safe event bus) |
| `gui` | Dashboard (Swing, custom painted) - header, sidebar, 6 pages |

## Layout / text-fit audit
`test/TextAudit.java` draws every page at 7 window sizes and reports text that overlaps other text or is cut off:
```
java -Dlaundry.font="DejaVu Sans" -cp out TextAudit normal      # or: congested   (try fonts: FreeSans, Carlito)
```
