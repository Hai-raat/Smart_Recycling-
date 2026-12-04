# Requirements traceability

Status key: **Done** = implemented and checked. (After the redesign no item is still open.)

## Course requirements (simulator)

| # | Requirement | Implementation | Evidence | Status |
|---|-------------|----------------|----------|--------|
| 1 | At least 4 service points, not a straight line, several paths | 9 service points; Sorting branches into Plastic, Paper, Glass, Metal and Reject; the 4 material lines join again at Dispatch (`MyEngine.runEvent`) | `MyEngineTest.contaminatedWasteIsRejectedAndRecyclableIsNot`, `massBalanceHolds` | Done |
| 2 | Distributions or their parameters can be changed | `DistributionSpec` (5 kinds, mean, spread) for arrivals and each station; material mix, batch size, capacities, seed (`SimulationConfig`) | `DistributionSpecTest` (4 tests), `MyEngineTest.moreWasteMeansMoreReceived` | Done |
| 3 | JavaFX GUI for inputs and outputs | `simu.view`: `SettingsPanel` (short column + More settings), `FacilityView`, `ResultsPanel` (+ Past runs); 2 tabs | GUI sessions in `docs/Testing.md` (2026-12-04) | Done |
| 4 | Run is visualised / animated | `FacilityView` calm-flow canvas + `AnimationTimer`; geometry in `FlowLayout`; batch dots from `Move` records | `FlowLayoutTest` (5 tests), GUI sessions, `docs/images/facility_running.png` | Done |
| 5 | External data repository | `FileScenarioRepository` (scenarios), `CsvRunHistory` (history), `ResultsCsv` (export) | `PersistenceTest` (7 tests) | Done |
| 6 | Runs autonomously, can be influenced while running | `SimulationRunner`: pause, resume, step, speed, break/repair a machine | `SimulationRunnerTest` (4 tests) | Done |
| 7 | Suitable for general use | 5 everyday inputs on screen, rest under More settings; legend; readable fonts; one calm colour scheme; tooltips, Help, validation messages, example scenarios | GUI sessions incl. minimum window size | Done |

## Definition-document promises (report chapters 1 to 4)

| Promise | Where | Status |
|---------|-------|--------|
| Start, pause, resume, reset, step, visualization speed | `SimulationRunner`, `SimulatorController` | Done |
| Stations show idle, processing, waiting | `StationState` (Idle, Processing, Blocked, Broken) | Done ("waiting" = Blocked) |
| Configurations and results stored in CSV files | results and history CSV; scenarios `.properties` | Partial: see plan step 3 |
| Abstract `ServicePoint` with station subclasses | one concrete `ServicePoint` | Partial: see plan step 3 |
| Visualization speed does not change the model | `SimulationRunner.pace` changes wall-clock time only | Done |
| Remaining batches counted at the end | `SimulationResults.remainingKg`, `batchesRemaining` | Done |
| Optional machine downtime | `StationFailureEvent`, `breakdownMtbf`, `repairMean` | Done |
| Random seed for reproducibility | `SimulationConfig.seed` | Done (`sameSeedGivesSameResult`) |
| Printouts: received, processed, dispatched, rejected, remaining, waiting time, queue length, utilization, storage occupancy, throughput, recovery rate | `SimulationResults`, `StationResult`, `StorageResult` | Done |

## Statistic definitions

| Measure | Definition in code |
|---------|--------------------|
| Received | kg of all batches created by arrivals |
| Sorted | kg of recyclable batches that left Sorting for a material line (contaminated waste is not counted) |
| Processed | kg that finished a material line (counted once, also if it then waits blocked) |
| Dispatched (recovered) | kg that finished Dispatch |
| Rejected | kg that finished the Reject station |
| Remaining | received - dispatched - rejected |
| Recovery rate | dispatched / received |
| Throughput | dispatched kg / simulated minutes |
| Mean time in system | mean of (leave time - arrival time) over dispatched and rejected batches |
| Mean wait (station) | mean queue time of batches that **started** service at that station |
| Utilization | time-integral of busy + blocked servers / (servers x run length) |
| Storage occupancy | time-weighted mean level and max level; "full" = at least 95 % of capacity |
