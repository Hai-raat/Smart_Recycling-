# Architecture

## MVC and data flow

    +---------------------+      SimulationConfig       +------------------------+       +-------------+
    | View (JavaFX)       | --------------------------> | Controller             | ----> | Model       |
    |  SimulatorGUI       |                             |  SimulatorController   |       |  MyEngine   |
    |  SettingsPanel      | <-------------------------- |  SimulationRunner      | <---- |  ServicePoint
    |  FacilityView       |  FacilitySnapshot,          |  (via ISimulatorUI)    |       |  Storage ...|
    |  ResultsPanel ...   |  SimulationResults, history +------------------------+       +-------------+
    +---------------------+                                       |
                                                                  v
                                                       persistence (files)

* **Top to bottom (view -> model):** `SettingsPanel.readConfig()` turns the text fields into a `SimulationConfig`;
  `SimulatorController.start(config)` validates it and creates a `MyEngine`. Pause, step, speed and "break machine"
  commands go the same way.
* **Bottom to top (model -> view):** the engine produces immutable `FacilitySnapshot`s (state of every station and
  storage, moves of batches) and finally `SimulationResults`. The controller passes them to the view through the
  `ISimulatorUI` interface. At start-up the model's default scenario fills the input fields.
* The controller contains no JavaFX types, so it could be reused with another view (the console version uses the same model).

## Model (package `simu.model`)

| Class | Role |
|-------|------|
| `MyEngine` | extends the framework `Engine`; schedules events, runs the A, B and C phases, routes batches, produces snapshots and results |
| `ServicePoint` | FIFO queue, N parallel servers, own statistics, blocking and breakdown handling |
| `Storage` | finite capacity per material, fill-level statistics |
| `Customer` | one waste batch: type, quantity, timing |
| `DistributionSpec` | user-selectable distribution (kind, mean, spread) that creates an `eduni` generator |
| `SimulationConfig`, `StationConfig` | all user inputs, with validation |
| `FacilitySnapshot`, `StationView`, `StorageView`, `Move` | immutable pictures for the animation |
| `SimulationResults`, `StationResult`, `StorageResult` | measured outputs |
| `EventType`, `StationFailureEvent` | event types (arrival, service ended, breakdown/repair) |

### Event handling (three-phase method)

1. **A phase:** the clock jumps to the time of the next event in the event list.
2. **B phase:** every event due at that time is executed (`runEvent`): an arrival creates a batch; "service ended"
   moves a batch to the next place; a breakdown or repair changes a machine's state.
3. **C phase:** `tryCEvents` starts everything that can now start: releases batches blocked by a full storage,
   lets free trucks take the oldest batch from storage, and starts service wherever a server and a waiting batch exist.

Because the framework's `Event` does not carry a customer, each `ServicePoint` keeps its own list of batches in
service and completes the one with the earliest end time. Failure events implement `IEventType` and carry the station number.

## Threads (package `simu.controller`)

`SimulationRunner` runs the engine in its own thread. All access to the engine happens while holding one lock, so the
JavaFX thread (pause, step, break a machine) and the simulation thread never use it at the same time.
Pause uses `wait()` / `notifyAll()`. Pacing: one simulated minute lasts 200 ms at 1x speed; the speed can change while running.
Snapshots are published at most about 60 times a second. The view stores the latest snapshot in a `volatile` field and
a queue of moves; an `AnimationTimer` on the JavaFX thread draws them, so the simulation thread never touches JavaFX objects.

## View (package `simu.view`)

`SimulatorGUI` is a `BorderPane` with these parts:
* one header row: title, run controls, speed, clock, Help;
* `SettingsPanel` on the left: 5 everyday inputs plus a collapsed "More settings" `TitledPane`;
* a `TabPane` with **Facility** and **Results** in the middle;
* a status bar at the bottom.

| Class | Role |
|-------|------|
| `FacilityView` | "calm flow" animation on a `Canvas`. It draws pipes, stations as circles (queue length inside, ring colour = state), storage tanks and batch dots moving along the pipes. It has a legend row above the drawing and 4 number tiles below. Clicking Sorting or a material line reports its station number to the controller |
| `FlowLayout` | pure geometry with no JavaFX types: node positions as fractions of the canvas size, axis-aligned routes between nodes, the point at a fraction of a route, and hit-testing. Unit tested in `FlowLayoutTest` |
| `SettingsPanel` | converts between the input fields and a `SimulationConfig` |
| `ResultsPanel` | summary cards, two charts, station and storage tables, the "Past runs" section (`HistoryPanel`) and CSV export |
| `Palette` | colours for materials and station states, shared by the animation and the legend |

Styling is in `style.css`.

## Persistence (package `simu.persistence`)

| Class | Role |
|-------|------|
| `ScenarioRepository` (interface), `FileScenarioRepository` | named scenarios as `.properties` files in `data/scenarios` |
| `ConfigProperties` | `SimulationConfig` <-> `Properties`; missing keys fall back to defaults |
| `RunHistory` (interface), `CsvRunHistory`, `RunRecord` | one CSV line per finished run in `data/run_history.csv` |
| `ResultsCsv` | export of settings and results of one run |
| `DefaultScenarios` | example scenarios created at first start |
