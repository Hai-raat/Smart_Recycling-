# User manual

## 1. Start screen

![Start](images/start_screen.png)

On the left are the settings, in the middle the three tabs (**Facility**, **Results**, **History**), and on top
the run controls. The program starts with the scenario "Normal shift" loaded, so you can just press **Start**.

## 2. Settings (left panel)

| Section | What you can change |
|---------|---------------------|
| Scenario | Load, save (Save as...) or delete a saved set of settings |
| Simulation | Duration in simulated minutes (480 = one 8-hour shift); random seed (0 = different every run, any other number repeats the same run) |
| Arrivals | Distribution, mean and spread of the time between batches; smallest and largest batch (kg) |
| Material mix | Relative share of plastic, paper, glass, metal and contaminated waste |
| Stations | For each of the 9 stations: capacity (how many batches at once; for Dispatch, trucks) and the processing-time distribution (kind, mean, spread) |
| Storage capacity | Capacity in kg of each of the four storage areas |
| Machine breakdowns | Mean time between random breakdowns (0 = off) and mean repair time |

The word next to the spread box depends on the distribution: Normal and Log-normal use the standard
deviation, Uniform uses the plus/minus width, Erlang uses the shape (a whole number), Exponential uses no spread.
Hover over any box for a tip. If a value is not allowed, a red message appears at the bottom.
The settings are locked while a run is in progress.

## 3. Running a simulation

![Running](images/facility_running.png)

* **Start** begins a run. **Pause / Resume** (or the space bar) stops and continues it.
* **Step** moves forward to the next event while paused.
* **Speed** slider: 0.25x to 16x, or **Max** to finish as fast as possible. It can be changed at any time.
* **Reset** stops the run and clears the picture.

What you see: coloured dots are batches (P plastic, A paper, G glass, M metal, X contaminated).
Each station shows its state (**Idle**, **Processing**, **Blocked**, **Broken**) and the batches waiting in its queue.
Storage areas show how full they are. The tiles below show waste arrived, sorted, recovered (dispatched) and
rejected in tonnes.

**Influence the run:** click *Sorting* or any processing line to break it down; click again to repair it.

![Broken and blocked](images/facility_broken_blocked.png)

Orange "Blocked" means the finished batch cannot move on because the storage is full.
Red "Broken" means the machine is out of order (it finishes what it has started but takes no new work).

## 4. Results

![Results](images/results.png)

* Tiles: waste received, dispatched, rejected and still in the facility, recovery rate (dispatched / received),
  mean time in system, throughput and the **bottleneck** (the busiest station).
* Charts: batches in the facility over time, and utilization of each station.
* Tables: per station (served, utilization, wait, queue, time blocked, time broken) and per storage area.
  Rows in red are working at 85 % or more of their capacity.
* **Export results (CSV)** saves settings and results of the run to a file.

## 5. Comparing scenarios

Every finished run is added to the **History** tab and to `data/run_history.csv`.
Typical experiment: run "Rush hour (twice the waste)", then "Rush hour with extra machines", and compare
the recovery rate, time in system and bottleneck in the History tab.

![History](images/history.png)

Example scenarios included: Normal shift, Rush hour, Rush hour with extra machines, Small storage and slow trucks,
Glass-heavy material mix, Machine breakdowns, Repeatable run (seed 42).

## 6. Terms

*Utilization*: share of the time a station was busy. *Blocked*: share of time lost because storage was full.
*Recovery rate*: dispatched waste divided by received waste. *Throughput*: dispatched kg per simulated minute.
The results come from the model's assumptions and are not exact predictions for a real facility.
