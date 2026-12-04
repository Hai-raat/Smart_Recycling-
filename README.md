# Smart Recycling Facility Simulator

A Java / JavaFX discrete-event simulator of a recycling facility. Batches of plastic, paper, glass,
metal and contaminated waste arrive, are weighed and sorted, follow their own processing line into a
storage area with limited capacity, and leave by truck. You can change the settings, watch the facility
animate, influence the run while it is going, and compare scenarios to find the bottleneck.

![Facility animation](docs/images/facility_running.png)

## Run it

Requires JDK 17 or newer and Maven.

    mvn javafx:run        # start the GUI
    mvn test              # run the unit tests

In an IDE, run `simu.Main` (GUI) or `simu.textui.TextSimulator` (console version, same model).
Data files are created in a `data/` folder next to where the program is started.

## What the facility looks like

    ARRIVAL -> Reception -> Weighing -> Sorting -+-> Plastic -> [Storage] -+
                                                 +-> Paper   -> [Storage] -+-> Dispatch -> exit
                                                 +-> Glass   -> [Storage] -+
                                                 +-> Metal   -> [Storage] -+
                                                 +-> Reject -> exit   (contaminated waste)

9 service points and 4 storage areas, with several parallel routes after sorting.
A full storage blocks the processing line that feeds it, so a delay in one place spreads to others.

## Requirements checklist

| # | Requirement | Where it is met |
|---|-------------|-----------------|
| 1 | At least 4 service points, not a straight line, several paths | 9 service points; Sorting splits into 5 routes (4 materials + reject) that merge again at Dispatch |
| 2 | Distributions or their parameters can be changed | Arrival interval and every station's processing time: choose Normal, Exponential, Uniform, Erlang or Log-normal and edit mean and spread (`DistributionSpec`). Also material mix, batch size, capacities, seed |
| 3 | JavaFX GUI for inputs and outputs | `SettingsPanel` (inputs: short column + "More settings"), `FacilityView` and `ResultsPanel` with its "Past runs" section `HistoryPanel` (outputs); two tabs, Facility and Results |
| 4 | Run is visualised / animated | `FacilityView` + `FlowLayout`: "calm flow" canvas animation. Stations are circles with the queue length inside and a ring colour for the state; coloured batch dots glide along the pipes; storage tanks fill up |
| 5 | External data repository | Scenarios stored as `data/scenarios/*.properties`; every finished run appended to `data/run_history.csv`; results export to CSV (`persistence` package, behind the `ScenarioRepository` and `RunHistory` interfaces) |
| 6 | Autonomous, but can be influenced while running | Pause / resume, single step, speed slider (0.25x to Max), click a machine to break it down or repair it (`SimulationRunner`) |
| 7 | Suitable for general use | Only 5 everyday settings on screen (the rest under "More settings"), legend above the animation, large sans-serif text, one calm colour scheme, tooltips, Help dialog, readable error messages, example scenarios |

Extra variability: random breakdowns and repairs, random batch sizes and material mix, optional fixed
random seed for repeatable runs, blocking when storage is full.

## Course material used

| Module | Used in this project |
|--------|----------------------|
| 1 Fundamentals | control structures, arrays, arithmetic throughout the model |
| 2 Data structures, objects | `LinkedList`, `PriorityQueue`, `EnumMap`, `List`; association between engine, service points and storages |
| 3 Advanced Java | interfaces (`ISimulatorUI`, `ScenarioRepository`, `RunHistory`, `IEventType`), enums, records, packages and modifiers, file streams and `IOException` handling |
| 4 Version control | the project is kept in Git |
| 5 Multithreading | `SimulationRunner` runs the engine in its own thread; `synchronized` / `wait` / `notifyAll` for pause and step; `Platform.runLater` |
| 6 GUI, events, MVC | JavaFX with layouts (`BorderPane`, `GridPane`, `HBox`, `VBox`, `TabPane`, `TitledPane`), CSS, `Canvas` and `AnimationTimer`, mouse and keyboard events, strict model / view / controller split |
| 7 Persistence | file-based repository behind interfaces (see "Notes" below) |
| 8 Testing, lambdas | JUnit 5 tests, Javadoc in `docs/javadoc.zip` (unzip and open index.html), lambdas and streams in the tables, repository and results |

## Project structure

    src/main/java
      eduni/...            random distribution library (supplied, unchanged)
      simu/framework       three-phase simulation framework (supplied, unchanged)
      simu/model           the facility: MyEngine, ServicePoint, Storage, Customer, SimulationConfig, ...
      simu/persistence     scenario and run-history repositories, CSV export
      simu/controller      SimulatorController, SimulationRunner, ISimulatorUI
      simu/view            JavaFX: SimulatorGUI, SettingsPanel, FacilityView (+ FlowLayout geometry), ResultsPanel, HistoryPanel, Palette
      simu/textui          console version
    src/main/resources     style.css
    src/test/java          JUnit tests
    docs                   user manual, architecture, testing notes, screenshots, javadoc.zip

More detail: [docs/Architecture.md](docs/Architecture.md), [docs/UserManual.md](docs/UserManual.md),
[docs/Testing.md](docs/Testing.md).

## Notes

* `simu/framework` and `eduni` are the supplied code and are not modified. The framework's `Engine.run()`
  loop cannot be paused, so `MyEngine` overrides `run()` and adds `step()`; this is what makes pause,
  step and speed control possible.
* The supplied `eduni.distributions.Erlang` passes its arguments to the sampler swapped; `DistributionSpec`
  compensates for this (checked by a unit test).
* Persistence uses files (allowed by the project requirements). Because the GUI and controller only know
  the `ScenarioRepository` and `RunHistory` interfaces, a JDBC / JPA database version can be added as a
  new class without changing them.
