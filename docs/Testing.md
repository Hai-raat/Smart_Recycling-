# Testing

## Automated tests (JUnit 5, `mvn test`)

| Test class | What it checks |
|------------|----------------|
| `MyEngineTest` | mass balance (received = dispatched + rejected + remaining); same seed gives the same run; stepping gives the same result as running in one go; run ends exactly at the duration; utilization, blocked and broken shares stay between 0 and 100 %; a full storage blocks processing but never overflows; breakdowns create downtime and no breakdowns create none; more waste arrives with a shorter arrival interval; contaminated waste is rejected and clean waste is not; snapshots report moves and then clear them; a manually broken machine takes no new work and restarts after repair; storage level never goes negative; invalid input is rejected; an empty event list ends the run instead of crashing |
| `DistributionSpecTest` | each distribution kind produces the requested mean; sampled times are always positive; invalid parameters are rejected with a message |
| `PersistenceTest` | a scenario survives save and load; listing and deleting; unsafe file names; example scenarios are valid and installed once; run history append, reload and clear; CSV export |
| `SimulationRunnerTest` | a run at maximum speed finishes and delivers results; pause really stops time; step advances exactly one event; speed can be changed while running; a machine broken during a run shows in the snapshot |
| `FlowLayoutTest` | every route of the animation starts and ends at the right station; all route segments are horizontal or vertical; the position along a route is clamped to its ends; clicking a station finds it and empty space finds nothing; the layout scales from 120 x 80 to 3000 x 600 pixels |
| `PaletteTest` | each station state has its colour (working green, idle grey, waiting orange, broken red); the brand colour converts to CSS correctly |
| `ResultsTextTest` | the Received card also shows the waste still inside at the end, and the Recovered card the throughput (both are printouts promised in the definition document) |

## GUI checks

After the "calm flow" redesign (2026-12-04), a small test driver (not part of the project) ran the real GUI. It pressed
the buttons and saved screenshots. These sessions were checked:

| Session | Result |
|---------|--------|
| Default run at 2x; Pause, Step, Reset | dots move, ring colours and queue numbers change; after Reset the drawing, tanks and numbers are empty |
| Plastic clicked during a run | ring turns red and its queue grows; a second click repairs it |
| "Rush hour with extra machines" | stations with 2 machines show "n/2 busy" |
| "Small storage, slow trucks" loaded while "More settings" was closed | the hidden values are used: Dispatch is the bottleneck (93-94 % busy), storages fill and lines turn orange |
| Speed set to Max | the window stays responsive and the run finishes |
| Window at the minimum size (1000 x 660) | header, drawing and numbers all fit |
| Results tab after a run | cards, both charts, station table, past runs and the export button appear |

The Help dialog and the CSV file chooser were not opened by the driver. CSV export is covered by
`PersistenceTest.resultsExportWritesAFile`. Screenshots from these sessions are in `docs/images`.

## Simulation tests carried out (for report chapter 5)

Each scenario was run 20 times with different random seeds (default settings: 480 min, about 95 batches per run).
Values are averages.

| Scenario | Recovery rate | Mean time in system | Bottleneck | Observation |
|----------|---------------|---------------------|------------|-------------|
| Normal shift | 84 % | 25 min | Dispatch, about 69 % busy | one truck is the busiest resource even in a normal shift |
| Rush hour (twice the waste) | 70 % | 65 min | Sorting, about 96 % busy | queues grow in front of Sorting, much waste is still inside at the end of the shift |
| Doubling only Sorting and Plastic | 70 % | 58 min | Dispatch, about 95 % busy | more machines in front do not help: the bottleneck just moves to the single truck |
| Rush hour with extra machines (2 x Sorting, 2 x Plastic, 2 trucks) | 86 % | 21 min | Paper, about 69 % busy | adding capacity at the right places removes the bottleneck |
| Small storage, slow trucks | 51 % | 94 min | Dispatch, about 95 % busy | storages fill up, processing lines are blocked for a large part of the shift |
| Glass-heavy material mix | 83 % | 29 min | Glass in 14 of 20 runs | a change in the material mix moves the workload to another line |
| Machine breakdowns (every 120 min, repair 30 min) | 75 % | 49 min | varies | downtime appears in the "Broken" column and queues build in front of the broken machine |
| Repeatable run (seed 42) | 85 % | 28 min | Dispatch | running it twice gives identical results |
