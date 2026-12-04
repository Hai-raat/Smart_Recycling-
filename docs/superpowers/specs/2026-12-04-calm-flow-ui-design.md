# Design: simpler "Calm flow" interface

Status: waiting for approval. Date: 2026-12-04. Branch: `redesign`.

## Why

The simulator already meets all 7 course requirements (see `docs/REQUIREMENTS_TRACEABILITY.md`), but the screen shows
more than a casual user needs: 8 collapsible input sections, 3 tabs, 9 result cards and a 9-column table. The team
wants a screen that is **different, simple and still animated**, so a first-time user (or a grader) understands it in
seconds, and the demo looks good on a projector.

## Goals

* A first-time user can press **Start** without touching any setting and see waste move through the facility.
* One look at the facility shows: where batches are going (moving coloured dots), which station is busy, idle,
  waiting or broken (ring colour), how long each queue is (number in the circle) and how full each storage is (tank).
* The everyday inputs fit in one short column. Everything else is one click away, but never removed.
* Requirements 2, 3, 4, 6 and 7 stay visibly met. Every control the model supports remains reachable.

## Non-goals

* No change to the simulation model, the framework, the controller (`ISimulatorUI`, `SimulatorController`,
  `SimulationRunner`) or the persistence. Their 28 tests stay as they are and must keep passing.
* No new libraries (JavaFX controls and Canvas only).
* No dark theme, no wizard or step pages.

## Anti-goals (a failure even if it works)

* A setting that was configurable before can no longer be changed from the GUI (that would weaken requirement 2).
* The animation stutters or freezes the window (requirement 6 and responsiveness).
* The picture becomes busy again: more than about 5 kinds of things moving or blinking at once.

## Approaches considered

| | Approach | Trade-off | Decision |
|---|----------|-----------|----------|
| A | **Calm flow diagram**: round stations on thin lines, queue number inside, coloured ring for state, gliding dots, small storage tanks | Calm and readable, works on a projector, little to learn | **Chosen by the user** |
| B | Little factory: conveyor belts, crates, spinning gear, silos, truck | Playful, but busier and more moving parts to draw | Rejected |
| (earlier) | Three-step wizard / dark control room | Wizard cannot change settings while watching; dark theme is weaker for requirement 7 | Rejected |

## The design (decided)

### Window layout

```
+--------------------------------------------------------------------------------------------+
| ♻ Smart Recycling   [▶ Start] [⏸ Pause] [Step] [Reset]  Speed ━━●━ 2x   07:26 ▓▓▓░░  [Help] |
+------------------+-------------------------------------------------------------------------+
| Scenario      ▾  |  [ Facility ]  [ Results ]                                              |
|  Load  Save      |                                                                         |
| Batch arrives    |      (2)───(0)───(3)──┬──(1) Plastic ──[▮] ─┐                           |
|  Exponential ▾ 5 |    Recept Weigh Sort  ├──(0) Paper   ──[▮] ─┤                           |
| Batch size kg    |                       ├──(2) Glass   ──[█] ─┼──(1) Dispatch ──>         |
|  200 – 1500      |                       ├──(0) Metal   ──[▯] ─┘                           |
| Run length  480  |                       └──(0) Reject  ─────────────────────>             |
| Random seed   0  |      ● busy  ● idle  ● waiting  ● broken     ● plastic ● paper ...      |
|                  |                                                                         |
| [More settings ▸]|  Received 13.9 t | Recovered 8.2 t | Rejected 0.6 t | In facility 7   |
+------------------+-------------------------------------------------------------------------+
| status line: hints and error messages                                                      |
+--------------------------------------------------------------------------------------------+
```

* **Top bar:** title, Start (says "Run again" after a run), Pause/Resume, Step, Reset, speed slider (0.25x to Max),
  clock and progress bar, Help. The Space bar pauses and resumes. This is the same behaviour as today, with less text.
* **Left column (always visible):** Scenario (choose, Load, Save as..., Delete), arrival distribution (kind, mean,
  spread), batch size min and max, run length, random seed.
* **"More settings"** opens the rest *below the main fields in the same column* (a scrollable expander, closed by
  default): station capacities and processing-time distributions (all 9 stations), material mix, storage capacities
  and breakdowns. These are the same fields as today, so nothing is lost.
* Inputs lock while a run is active, as today.

### Facility tab (the animation)

* Canvas drawing in the layout above, scaled to the window. Thin pale-grey lines join the stations, and the 4 material
  lines meet at Dispatch.
* **Station** = a circle with the queue length in the middle and its name underneath. The ring colour shows the
  state: green = processing, grey = idle, orange = waiting/blocked (storage full), red = broken. A station with
  capacity > 1 shows "2/3 busy" under its name.
* **Material lines** use their material colour as a thin outer accent, so the 4 routes are easy to tell apart.
* **Storage** = a small tank next to each line that fills from the bottom with the material colour. The tank outline
  turns orange at 90 % or more. A label shows the percentage.
* **Batches** = small dots in the material colour (blue plastic, amber paper, green glass, grey metal, red
  contaminated) that glide along the line from station to station (taken from the model's `Move` records, as today).
* **Click** Sorting or a processing line to break it down or repair it (as today). A tooltip-style hint below the
  legend says so.
* Before the first run: the empty diagram, with "Press Start to run the simulation".
* **Below the canvas:** 4 big numbers: Received (t), Recovered (t), Rejected (t) and In facility (batches).

### Results tab

One scrolling page:
1. 6 summary cards: Received, Recovered, Rejected, Recovery rate, Time in system, Bottleneck (name and % busy).
2. The two existing charts: batches in the facility over time, and station utilization.
3. The station table, slimmed to: Station, Served, Utilization, Mean wait, Max queue, Blocked, Broken.
   Bottleneck rows are highlighted.
4. A **"Past runs"** section (today's History tab) with the run-history table and Clear.
5. **Export CSV** button.

The **History tab is removed** and its content moves into Results, so there are 2 tabs instead of 3.

### Look

* Light theme. The new green palette started earlier is kept: background `#f3f7f4`, brand green `#1e7a4c`,
  ink `#1c2b25`, plus the material colours and state colours.
* System font, at least 13 px for labels and 20 px+ for the big numbers. No gradients or shadows except a soft
  card shadow.

## Constraints

* Java 17 source level (until plan stage 4 changes it), JavaFX 21 controls and Canvas, no new dependencies.
* The view may only touch the model through `FacilitySnapshot`, `SimulationResults` and `SimulationConfig`, as today.
* All FX updates stay on the FX thread (`AnimationTimer`, `Platform.runLater`), as today.

## Left to the builder

* Exact pixel layout, spacing and font sizes within the rules above.
* Whether "More settings" is a `TitledPane` or a toggle button that shows a `VBox`.
* How to split `FacilityView` drawing code (one class is fine if it stays readable).
* Help text wording (must match the new screen).

## Done when

* `mvn clean test` passes (28 existing tests plus any new view-independent tests).
* `mvn javafx:run`: a default run animates; pause, step, speed, reset and break/repair all work; the Results tab shows
  cards, charts, table and past runs; export writes a CSV; save and load of a scenario work from the left column.
* New screenshots replace the ones in `docs/images`, and README / UserManual describe the new screen.
