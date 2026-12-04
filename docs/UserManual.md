# User manual

## 1. Start screen

![Start](images/start_screen.png)

* **Top bar:** run controls (Start, Pause, Step, Reset), speed, clock and Help.
* **Left:** the settings.
* **Middle:** two tabs, **Facility** (the animation) and **Results**.

The program starts with the scenario "Normal shift" loaded, so you can just press **Start**.

## 2. Settings (left column)

The settings you change most are always visible:

| Setting | What it means |
|---------|---------------|
| Scenario | Choose a saved set of settings and press **Load**; **Save as...** stores the current settings under a name; **Delete** removes one |
| Batch arrives every (min) | Distribution, mean and spread of the time between two batches of waste |
| Batch size (kg) | Smallest and largest batch |
| Run length (min) | Simulated time of the run (480 = one 8-hour shift) |
| Random seed | 0 = a different run every time; any other number repeats exactly the same run |

Open **More settings** for everything else:

| Group | What you can change |
|-------|---------------------|
| Stations | For each of the 9 stations: machines (how many batches at once; for Dispatch, trucks) and the processing-time distribution (kind, mean, spread) |
| Material mix | Relative share of plastic, paper, glass, metal and contaminated waste |
| Storage size (kg) | Capacity of each of the four storage areas |
| Machine breakdowns | Mean time between random breakdowns (0 = off) and mean repair time |

The spread value depends on the distribution:
* **Normal and Log-normal:** standard deviation.
* **Uniform:** plus/minus width.
* **Erlang:** shape (a whole number).
* **Exponential:** no spread.

Hover over any box for a tip. If a value is not allowed, a red message appears at the bottom.
The settings are locked while a run is in progress.

## 3. Running a simulation

![Running](images/facility_running.png)

* **Start** begins a run. **Pause / Resume** (or the Space bar) stops and continues it.
* **Step** moves forward to the next event while paused.
* **Speed** slider: 0.25x to 16x, or **Max** to finish as fast as possible. It can be changed at any time and only
  changes how fast the run is shown, never the simulated results.
* **Reset** stops the run and clears the picture.

What you see:

* Each **circle** is a station. The number inside is how many batches are waiting in its queue.
* The **ring colour** shows what the station is doing:
  * green = working
  * grey = idle
  * orange = waiting, because its storage is full and the finished batch cannot move on
  * red = broken
* A station with more than one machine also shows, for example, "2/3 busy".
* **Coloured dots** are batches of waste moving between stations: blue plastic, yellow paper, green glass, grey metal,
  red contaminated.
* The **tanks** next to the material lines show how full each storage area is. The outline turns orange at 90 % or more.
* The four numbers below show the waste received, recovered (dispatched) and rejected so far, and the number of
  batches in the facility.

**Influence the run:** click *Sorting* or any material line (Plastic, Paper, Glass, Metal) to break it down, and click
again to repair it. A broken machine finishes what it has started but takes no new work.

## 4. Results

![Results](images/results.png)

* **Cards:**
  * waste received (with what is still inside at the end), recovered (with the throughput in kg/min) and rejected
  * recovery rate (recovered / received)
  * mean time in the facility
  * the **bottleneck**, which is the busiest station
* **Charts:** batches in the facility over time, and the utilization of each station.
* **Station table:** for each station, how many batches it served, utilization, mean wait, max queue, time blocked
  and time broken. Rows in red are working at 85 % or more of their capacity. Below it is a table for the storage areas.
* **Past runs:** every finished run is listed here and saved to `data/run_history.csv`, so scenarios can be
  compared. A typical experiment is to run "Rush hour (twice the waste)", then "Rush hour with extra machines", and
  compare the recovery rate, time in system and bottleneck.
* **Export results (CSV):** saves the settings and the full results of the run to a file.

Example scenarios included:
* Normal shift
* Rush hour (twice the waste)
* Rush hour with extra machines
* Small storage, slow trucks
* Glass-heavy material mix
* Machine breakdowns
* Repeatable run (seed 42)

## 5. Terms

| Term | Meaning |
|------|---------|
| Utilization | Share of the time a station was busy |
| Blocked | Share of time lost because the storage was full |
| Recovery rate | Dispatched waste divided by received waste |
| Throughput | Dispatched kg per simulated minute |

The results come from the model's assumptions and are not exact predictions for a real facility.
