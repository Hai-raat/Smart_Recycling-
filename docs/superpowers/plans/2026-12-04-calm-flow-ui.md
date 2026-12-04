# Calm Flow UI Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the busy JavaFX screen with the simpler, animated "Calm flow" interface. The model, controller and persistence stay unchanged.

**Architecture:** The view keeps its current plumbing: `ISimulatorUI`, immutable `FacilitySnapshot` hand-over and an `AnimationTimer` drawing on a `Canvas`.
The diagram geometry moves out of `FacilityView` into a pure, unit-tested class `FlowLayout`. `FacilityView` only draws.
`SettingsPanel` gets a short main column plus a "More settings" expander. `ResultsPanel` absorbs `HistoryPanel`, so the window has 2 tabs.

**Tech Stack:** Java (release 17), JavaFX 21.0.2 (controls, Canvas), JUnit 5.10.2, Maven. Maven runs as
`"C:\Program Files\JetBrains\IntelliJ IDEA 2026.3\plugins\maven-plugin\lib\maven3\bin\mvn.cmd"` (written `mvn` below).

**Spec:** `docs/superpowers/specs/2026-12-04-calm-flow-ui-design.md`

## Global Constraints

* No change to `simu.model`, `simu.framework`, `simu.controller`, `simu.persistence`, except Task 1's guard in `MyEngine.step()`.
* No new dependencies. Only JavaFX controls and Canvas.
* Every setting configurable today stays reachable in the GUI (requirement 2).
* FX objects are touched only on the FX thread (`AnimationTimer` / `Platform.runLater`), as today.
* Colours: background `#f3f7f4`, brand `#1e7a4c`, ink `#1c2b25`, muted `#64736c`, pipe `#dbe6df`, plastic `#2f7de1`,
  paper `#e3a21a`, glass `#1f9d6b`, metal `#7b8794`, reject `#d64545`, idle `#b5c2bb`, ok `#22a55b`, warn `#ea8a00`, bad `#d64545`.
* Fonts: labels at least 13 px; the big numbers at least 20 px.
* The 28 existing tests keep passing after every task (`mvn -q test`).

## Review Focus

1. **Very small or very wide window**: the diagram must scale and never throw. Covered by the `FlowLayoutTest` scaling test (Task 3).
2. **Station capacity > 1** must show "n/m busy". Covered by the manual check in Task 4, step 4.
3. **Max speed**: thousands of moves per second must not freeze the window. The marker cap stays (`MAX_MARKERS`). Covered by the manual check in Task 4, step 4.
4. **Loading a scenario while "More settings" is closed** must still fill the hidden fields, and Start must use them. Covered by the manual check in Task 5, step 3.
5. **Reset while paused** must clear dots, tanks and numbers. Covered by the manual check in Task 6, step 4.

---

### Task 1: Small fixes (README conflict, empty event list)

**Files:**
- Modify: `README.md` (remove lines from `<<<<<<< HEAD` through `=======`, and from `=======` through `>>>>>>> f6ff3da...`; keep the HEAD block's text)
- Modify: `src/main/java/simu/model/MyEngine.java` (`step()`)
- Test: `src/test/java/simu/model/MyEngineTest.java`

- [ ] **Step 1: Write the failing test** `stepWithEmptyEventListEndsTheRunInsteadOfCrashing`. Build a default `SimulationConfig` engine, call `prepare()`, drain the event list through a test-only route. Simplest route: subclass `MyEngine` in the test, override `initialize()` to schedule nothing, then assert `step()` returns `false`, `isFinished()` is `true` and `getTime() == config.getDuration()`.
- [ ] **Step 2:** Run `mvn -q test -Dtest=MyEngineTest`. Expected: FAIL with `NullPointerException`.
- [ ] **Step 3:** In `MyEngine.step()`, before reading `getNextEventTime()`, add a guard that treats an empty event list like "next event after the duration". `EventList` is supplied code and cannot change. Catch the empty case with a `protected boolean eventListEmpty()` in `MyEngine` that uses `eventList` through a `try/catch (NullPointerException)` on `getNextEventTime()`, and add a Javadoc comment saying why.
- [ ] **Step 4:** Run `mvn -q test`. Expected: all 29 tests pass. Check `README.md` has no `<<<<<<<`, `=======` or `>>>>>>>` lines.
- [ ] **Step 5: Commit** `fix: guard empty event list; resolve README conflict`.

### Task 2: New palette

**Files:**
- Modify: `src/main/java/simu/view/Palette.java`
- Test: `src/test/java/simu/view/PaletteTest.java` (new)

**Interfaces:**
- Produces: constants `PLASTIC, PAPER, GLASS, METAL, REJECT, INK, MUTED, BACKGROUND, CARD, PIPE, BRAND, IDLE, OK, WARN, BAD` (values from Global Constraints). `Color of(WasteType)`, `Color of(int)`, `Color of(StationState)`, `String css(Color)`.
- Removed: `TEAL, SORTING, ROAD, ROAD_LINE, CARD_BORDER`. Only the old `FacilityView` uses them, and Task 4 replaces it, so Tasks 2 and 4 must land in the same commit, **or** keep those 5 constants marked `@Deprecated` until Task 4 deletes them. Choose the second option.

- [ ] **Step 1: Write failing tests:** `stateColours` asserts `of(PROCESSING)==OK`, `of(BLOCKED)==WARN`, `of(DOWN)==BAD`, `of(IDLE)==IDLE`. `cssOfBrand` asserts `css(BRAND).equals("#1e7a4c")`.
- [ ] **Step 2:** Run `mvn -q test -Dtest=PaletteTest`. Expected: FAIL (no `of(StationState)`, `BRAND` missing).
- [ ] **Step 3:** Implement the new constants and `of(StationState)`.
- [ ] **Step 4:** Run `mvn -q test`. Expected: all pass.
- [ ] **Step 5: Commit** `feat(view): calm-flow palette`.

### Task 3: `FlowLayout`, the pure diagram geometry

**Files:**
- Create: `src/main/java/simu/view/FlowLayout.java`
- Test: `src/test/java/simu/view/FlowLayoutTest.java`

**Interfaces:**
- Produces (all plain doubles, no JavaFX types):
  - `FlowLayout(double width, double height)`
  - `double[] center(FacilityNode n)` returns `{x, y}` in pixels. Normalised positions × size, as in the spec drawing: main line at y 0.45, Reception 0.10, Weighing 0.22, Sorting 0.34, lines at x 0.56 with y 0.10/0.30/0.50/0.70 for Plastic/Paper/Glass/Metal and 0.90 for Reject, storages at x 0.72 on the same y, Dispatch at (0.88, 0.45), ARRIVAL at x −0.02, EXIT at x 1.02.
  - `double radius()` = station circle radius = `clamp(min(width, height) * 0.045, 14, 30)`.
  - `double[][] path(FacilityNode from, FacilityNode to)` returns polyline points from centre to centre. Moves between different y values bend at a junction x (0.45 after Sorting, 0.80 before Dispatch) so lines stay horizontal or vertical. `REJECT → EXIT` stays on its own y.
  - `static double[] pointAt(double[][] path, double fraction)`: fraction is clamped to 0..1.
  - `FacilityNode hit(double x, double y)` returns the station or storage whose circle or tank contains the point, else `null`.
  - `static final FacilityNode[][] PIPES`: the 18 connections now held in `FacilityView.ROADS`.

- [ ] **Step 1: Write failing tests:**
  - `pathStartsAndEndsAtNodeCentres`: for every pair in `PIPES`, `path(a,b)[0]` equals `center(a)` and the last point equals `center(b)` (±0.001).
  - `pathSegmentsAreAxisAligned`: every segment of every path has equal x or equal y.
  - `pointAtEnds`: `pointAt(p,0)` equals the first point, `pointAt(p,1)` and `pointAt(p,1.7)` equal the last point, and `pointAt(p,-1)` equals the first point.
  - `hitFindsSortingAndMissesEmptySpace`: `hit(center(SORTING))==SORTING` and `hit(1,1)==null`.
  - `scalesWithoutErrors`: for sizes (120×80), (900×500) and (3000×600), all centres are finite and `radius()` is in 14..30.
- [ ] **Step 2:** Run `mvn -q test -Dtest=FlowLayoutTest`. Expected: compile FAIL.
- [ ] **Step 3:** Implement `FlowLayout`.
- [ ] **Step 4:** Run `mvn -q test`. Expected: all pass.
- [ ] **Step 5: Commit** `feat(view): FlowLayout geometry with tests`.

### Task 4: `FacilityView` draws the calm flow

**Files:**
- Modify: `src/main/java/simu/view/FacilityView.java` (keep `update`, `clear`, `setSpeed`, `start/stop`, `setOnMachineClicked`, `setOnSnapshot`, marker queue and frame throttling; replace the layout and drawing methods)
- Modify: `src/main/java/simu/view/Palette.java` (delete the 5 deprecated constants)

**Interfaces:**
- Consumes: `FlowLayout` (Task 3), `Palette` (Task 2).
- Produces: same public API as today, so `SimulatorGUI` needs no change for this task. The tiles become 4: Received (t), Recovered (t), Rejected (t), In facility (batches).

- [ ] **Step 1:** Make the canvas use a new `FlowLayout(w,h)` each frame. Draw in this order:
  1. background `BACKGROUND`;
  2. pipes in `PIPE`, 3 px;
  3. each material line's pipe segment to its storage in the material colour at 30 % opacity;
  4. stations: white circle with `radius()`, 4 px ring in `Palette.of(state)` (`IDLE` before the first snapshot), queue number in bold INK in the centre, name underneath (13 px), "n/m busy" under the name when `servers > 1`;
  5. storages: a tank (rounded rect 0.8r wide × 1.6r high) that fills from the bottom with the material colour by `fillRatio`, outline WARN at 0.9 or more, otherwise MUTED, "NN %" underneath;
  6. markers: dots of radius 6 in the material colour with a 1.5 px white edge, moving along `path(move.from, move.to)`;
  7. legend bottom-left (4 state dots and 5 material dots, 12 px) plus the hint "Click Sorting or a line to break it / repair it";
  8. "Press Start to run the simulation" in the empty area at top left when there is no snapshot.

  Clicking uses `layout.hit(x,y)`. Station indices are `SORTING..METAL` as today.
- [ ] **Step 2:** Delete the deprecated constants in `Palette`. Run `mvn -q test`. Expected: all pass, no compile errors.
- [ ] **Step 3:** Run `mvn -q javafx:run`, then Start with the defaults. Expected: dots glide, ring colours change, numbers in the circles move, tanks fill.
- [ ] **Step 4: Manual check (Review Focus 1–3):** resize to minimum and maximum (no exception in the console); load "Rush hour with extra machines" and confirm Sorting shows "n/2 busy"; set speed to Max (window stays responsive); click Plastic (ring turns red, click again to restore).
- [ ] **Step 5: Commit** `feat(view): calm-flow facility animation`.

### Task 5: Short settings column with "More settings"

**Files:**
- Modify: `src/main/java/simu/view/SettingsPanel.java`

**Interfaces:**
- Produces: unchanged public API (`showConfig`, `readConfig`, `setScenarioNames`, `setLocked`, `setOnSave/Load/Delete`).

- [ ] **Step 1:** Rebuild `content` as: Scenario (combo plus Load / Save as... / Delete buttons on one row), "Batch arrives every" (`DistRow`), "Batch size (kg)" (min – max on one row), "Run length (min)", "Random seed", then one `TitledPane("More settings")`, collapsed by default. It holds a `VBox` with the existing Stations grid, Material mix, Storage capacity and Breakdowns sections as plain headed groups (no nested TitledPanes). Keep every existing field object, so `showConfig` and `readConfig` stay the same. Shorten hints to one line each. Width: pref 330, min 300.
- [ ] **Step 2:** Run `mvn -q test`. Expected: all pass.
- [ ] **Step 3: Manual check (Review Focus 4):** with "More settings" closed, load "Small storage, slow trucks", open "More settings" (storage fields show the scenario's values), close it again, Start, and confirm on the Results tab that Dispatch is the bottleneck.
- [ ] **Step 4: Commit** `feat(view): short settings column with More settings`.

### Task 6: Two tabs (Results with Past runs), top bar, CSS, help

**Files:**
- Modify: `src/main/java/simu/view/ResultsPanel.java`
- Modify: `src/main/java/simu/view/HistoryPanel.java` (becomes a section: no outer padding, heading "Past runs", table pref height 220)
- Modify: `src/main/java/simu/view/SimulatorGUI.java`
- Modify: `src/main/resources/style.css`

**Interfaces:**
- Consumes: the `HistoryPanel` instance (`show(List<RunRecord>)`, `getClearButton()`).
- Produces: `ResultsPanel(HistoryPanel history)`. The old no-arg constructor is removed. `SimulatorGUI` creates `history` first and passes it in.

- [ ] **Step 1:** `ResultsPanel.showResults`: 6 cards. Received (t, batches), Recovered (dispatched t, batches), Rejected (t, batches), Recovery rate (%), Time in system (min), Bottleneck (name, % busy). Station table columns: Station, Served, Utilization, Mean wait (min), Max queue, Blocked, Broken. Keep the storage table, both charts and the hot-row rule. Add the history section and then the Export button at the bottom.
- [ ] **Step 2:** `SimulatorGUI`:
  * Header is one row: "♻ Smart Recycling" in BRAND, 20 px bold, then the existing controls. The subtitle line is dropped.
  * Tabs "Facility" and "Results" only.
  * Update the help text to describe circles, rings, tanks, dots and "More settings".
  * Scene 1280×800, min 1000×660.
- [ ] **Step 3:** `style.css`: swap the old colours for the palette values. `.root` font-size 13px. Tile value 22px. Primary button BRAND. Chart bar BRAND. Line series plastic blue and warn orange. Settings background `#f7faf8`.
- [ ] **Step 4:** Run `mvn -q clean test`. Expected: all pass. Then `mvn -q javafx:run` and check these manually:
  * full run at Max, then the Results tab shows the cards, charts, table, past runs and Export (save a CSV and open it);
  * Save as... and Load a scenario;
  * Review Focus 5: pause mid-run, Reset, and confirm the canvas shows no dots, tanks are empty and the numbers are 0.
- [ ] **Step 5: Commit** `feat(view): two-tab layout, past runs in results, new styling`.

### Task 7: Docs and screenshots

**Files:**
- Modify: `README.md` (requirement table rows 3, 4, 6, 7 and the screenshot), `docs/UserManual.md`, `docs/Architecture.md` (View section: `FlowLayout`, 2 tabs), `docs/IMPLEMENTATION_PLAN.md` (stage 1 and 2 done, progress log), `docs/REQUIREMENTS_TRACEABILITY.md` (Redo → Done with evidence)
- Replace: `docs/images/*.png` with new screenshots (start screen, running, results)

- [ ] **Step 1:** Take screenshots of the running app (Windows `Alt+PrtSc` by the user, or a JavaFX `snapshot` saved by a temporary main that is **not** committed) and save them over the old file names, keeping `facility_running.png`, `start_screen.png` and `results.png`. Delete `facility_broken_blocked.png` and `history.png`, and update every reference to them.
- [ ] **Step 2:** Update the docs to describe only what was built.
- [ ] **Step 3:** Run `mvn -q clean test`. Expected: all pass. `git grep -n "History tab"` returns nothing in `README.md` or `docs/`.
- [ ] **Step 4: Commit** `docs: describe calm-flow interface`.
