# Project audit

Date: 2026-12-04. Audited folder: `Desktop/Smart_Recycling-`, branch `main` at commit `70ddf0e` (same as GitHub `origin/main`).
The working tree was clean before the audit. Work continues on the local branch `redesign`.

## Environment

| Item | Found |
|------|-------|
| Java | JDK 27 installed. `pom.xml` compiles for release 17 |
| JavaFX | 21.0.2 from Maven (`javafx-controls`) |
| Maven | not on PATH; the copy bundled with IntelliJ IDEA 2026.3 works |
| JUnit | 5.10.2 |
| Git | 2.45.1. Remote: `github.com/Hai-raat/Smart_Recycling-` |
| Claude plugins | Superpowers 7.0.2 only. Caveman, Ponytail and Graphify are **not** installed |

## 1. What already works (verified)

* **Build and tests:** `mvn clean test` gives 28 tests and 0 failures (run on 2026-12-04).
* **GUI:** `mvn javafx:run` opens the simulator window (launched on 2026-12-04).
* **Model:** 9 service points (Reception, Weighing, Sorting, Plastic, Paper, Glass, Metal, Reject, Dispatch) and
  4 storages with finite capacity in kg. Sorting splits each batch into 1 of 5 routes, and the 4 material routes join again at Dispatch.
* **Discrete-event engine:** uses the supplied three-phase framework without changing it. `MyEngine` replaces the run loop
  with `step()` so the run can be paused and stepped. Events after the end time are never run, and the clock ends
  exactly at the duration (tested).
* **Queues and capacity:** FIFO queues, N parallel servers per station, and blocking when a storage is full. Blocking
  spreads back up the line.
* **Distributions:** arrivals and every station time can be Normal, Exponential, Uniform, Erlang or Log-normal, with
  editable mean and spread and validation. The bug in the supplied `Erlang` class is worked around and tested.
* **Optional breakdowns:** random breakdowns (MTBF and repair time) and manual break/repair by clicking a station.
* **Statistics:** received, sorted, processed, dispatched, rejected and remaining (kg and batches); mean time in system;
  throughput; recovery rate; per station: utilization, mean and max wait, mean and max queue, blocked share and down
  share; per storage: max level, mean level and full share. The bottleneck is the station with the highest utilization.
* **Mass balance** `received = dispatched + rejected + remaining` holds and is tested.
* **Reproducibility:** the same non-zero seed gives the same results (tested).
* **Threading:** `SimulationRunner` runs the engine on its own thread with one lock and `wait/notifyAll` for
  pause/step. The view only receives immutable snapshots and draws them with an `AnimationTimer` on the FX thread.
  Visualization speed only changes the wall-clock pacing, never the model.
* **Persistence:** scenarios are saved in `data/scenarios/*.properties`, run history in `data/run_history.csv`, and
  results can be exported to CSV. 7 example scenarios are installed at first start.
* **MVC:** the controller has no JavaFX types. A console version (`TextSimulator`) uses the same model.
* **Docs:** README, Architecture, UserManual and Testing (with 6 tested scenarios), screenshots, and `javadoc.zip`.

## 2. Partially implemented

| Topic | State |
|-------|-------|
| Configurations "in CSV files" (definition document 1, 4.3) | Configurations are `.properties` text files. History and export are already CSV |
| "Abstract ServicePoint class and its station subclasses" (definition document 4.6.1) | `ServicePoint` is one concrete class. The report text and the code disagree |
| Station state "waiting" (definition document 2) | States are Idle, Processing, Blocked and Broken. *Blocked* is the model's "waiting for storage" |
| JavaDoc | Comments exist and `docs/javadoc.zip` is committed, but `pom.xml` has no javadoc plugin, so `mvn javadoc:javadoc` is not set up |
| Java version | The master brief says Java 21; `pom.xml` targets 17. This works on JDK 21+ but does not match the brief |

## 3. Missing

* Nothing functional is missing for the 7 course requirements. See `REQUIREMENTS_TRACEABILITY.md`.
* The **user-requested change** is a **simpler and different-looking interface that still animates**. The current GUI
  has 8 collapsible input sections, 3 tabs, 9 result cards and a 9-column table, which is more than a casual user needs.
* Project-local Claude configuration (`CLAUDE.md`, `.claude/skills`, `.claude/agents`) does not exist yet.
* `docs/IMPLEMENTATION_PLAN.md`, `docs/REQUIREMENTS_TRACEABILITY.md` and a progress log were missing (added now).

## 4. Bugs and technical risks

| # | Finding | Severity |
|---|---------|----------|
| B1 | `README.md` on GitHub `main` still contains merge-conflict markers (`<<<<<<< HEAD` ... `>>>>>>>`) | High (visible to graders) |
| B2 | `EventList.getNextEventTime()` throws `NullPointerException` on an empty list. It cannot happen today because an arrival is always scheduled, but the engine relies on that silently. The framework must stay unchanged, so the guard belongs in `MyEngine.step()` | Low |
| B3 | `Clock` is a singleton. Two engines running at the same time (for example parallel tests) would share a clock. Tests run sequentially today | Low |
| B4 | Only 400 pending moves are kept per snapshot, so at Max speed some markers are skipped. This affects the picture only, not the model | Cosmetic |
| B5 | The `data/` folder (example scenarios and history) is committed. `run_history.csv` is in `.gitignore`, but older commits contain it | Cosmetic |
| R1 | The GUI classes (`FacilityView` 455 lines, `SettingsPanel` 289, `SimulatorGUI` 277) are the biggest and least tested part, and they are what the redesign replaces | Medium |
| R2 | The report (definition document) promises CSV configurations and ServicePoint subclasses. If the code does not change, the report must | Medium |

The earlier copy of the project (`Desktop/Smart_Recycling`, branch `simple-ui`) had an unfinished palette change that
did not compile. That folder was deleted at the user's request on 2026-12-04.

## 5. Smallest practical plan

See `IMPLEMENTATION_PLAN.md`. In short:

1. Fix the README (B1) and add the empty-event-list guard (B2). These are tiny and safe.
2. **Redesign the GUI (main task):** fewer inputs on screen, one clear animated facility view, simple controls, and
   results on one page. Keep the model, controller and persistence unchanged.
3. Close the report gaps: save scenarios as CSV, and either add `ServicePoint` subclasses or fix the report text.
4. Set up the javadoc plugin, align the Java version, and add the project-local Claude configuration.
5. Update the docs and screenshots to match the new interface.
