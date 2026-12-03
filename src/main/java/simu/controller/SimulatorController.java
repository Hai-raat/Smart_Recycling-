package simu.controller;

import simu.framework.Trace;
import simu.model.MyEngine;
import simu.model.SimulationConfig;
import simu.model.SimulationResults;
import simu.persistence.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Controller of the MVC structure: the link between the view and the model.
 *
 * <pre>
 *  View --SimulationConfig--> Controller --> MyEngine            (top to bottom)
 *  MyEngine --FacilitySnapshot / SimulationResults--> Controller --> View   (bottom to top)
 * </pre>
 * The controller never touches JavaFX; it talks to the view through {@link ISimulatorUI}.
 */
public class SimulatorController {
	private final ISimulatorUI ui;
	private final ScenarioRepository scenarios;
	private final RunHistory history;

	private SimulationRunner runner;
	private Thread runnerThread;
	private SimulationConfig lastConfig;
	private volatile SimulationResults lastResults;
	private volatile RunState state = RunState.IDLE;
	private double speed = 1.0;

	public SimulatorController(ISimulatorUI ui, ScenarioRepository scenarios, RunHistory history) {
		this.ui = ui;
		this.scenarios = scenarios;
		this.history = history;
		Trace.setTraceLevel(Trace.Level.ERR);       // keep the console quiet in the GUI version
	}

	/** Load saved data and fill the view: call once after the view has been built. */
	public void init() {
		try {
			DefaultScenarios.installIfEmpty(scenarios);
		} catch (IOException e) {
			ui.showError("Could not create example scenarios: " + e.getMessage());
		}
		refreshScenarioNames();
		SimulationConfig start;
		try {
			start = scenarios.load(DefaultScenarios.DEFAULT_NAME);
		} catch (IOException e) {
			start = new SimulationConfig();
			start.setName(DefaultScenarios.DEFAULT_NAME);
		}
		ui.showConfig(start);
		refreshHistory();
	}

	// ---- run control

	/** Start a new run with the values from the view. */
	public void start(SimulationConfig config) {
		try {
			config.validate();
		} catch (IllegalArgumentException e) {
			ui.showError(e.getMessage());
			return;
		}
		stopCurrentRun();
		lastConfig = config.copy();
		lastResults = null;
		MyEngine engine = new MyEngine(config);
		runner = new SimulationRunner(engine, new RunnerListener());
		runner.setSpeed(speed);
		runnerThread = new Thread(runner, "simulation");
		runnerThread.setDaemon(true);
		runnerThread.start();
	}

	public void pause() { if (runner != null && state == RunState.RUNNING) runner.pause(); }
	public void resume() { if (runner != null && state == RunState.PAUSED) runner.resume(); }
	public void step() { if (runner != null && (state == RunState.RUNNING || state == RunState.PAUSED)) runner.step(); }

	/** Stop the current run and return to the start state. */
	public void reset() {
		stopCurrentRun();
		state = RunState.IDLE;
		ui.setRunState(RunState.IDLE);
	}

	public void setSpeed(double factor) {
		speed = factor;
		if (runner != null) runner.setSpeed(factor);
	}

	/** The user clicked a machine in the animation: break it or repair it. */
	public void toggleBreakdown(int station) {
		if (runner != null && (state == RunState.RUNNING || state == RunState.PAUSED)) runner.toggleBreakdown(station);
	}

	private void stopCurrentRun() {
		if (runner != null) {
			runner.stop();
			try {
				if (runnerThread != null) runnerThread.join(500);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		runner = null;
		runnerThread = null;
	}

	// ---- scenarios and files

	public void saveScenario(String name, SimulationConfig config) {
		try {
			config.setName(name);
			scenarios.save(name, config);
			refreshScenarioNames();
			ui.showMessage("Scenario \"" + name + "\" saved.");
		} catch (IOException | IllegalArgumentException e) {
			ui.showError("Could not save scenario: " + e.getMessage());
		}
	}

	public void loadScenario(String name) {
		try {
			ui.showConfig(scenarios.load(name));
			ui.showMessage("Scenario \"" + name + "\" loaded.");
		} catch (IOException e) {
			ui.showError("Could not load scenario \"" + name + "\".");
		}
	}

	public void deleteScenario(String name) {
		try {
			scenarios.delete(name);
			refreshScenarioNames();
			ui.showMessage("Scenario \"" + name + "\" deleted.");
		} catch (IOException e) {
			ui.showError("Could not delete scenario: " + e.getMessage());
		}
	}

	public void clearHistory() {
		try {
			history.clear();
		} catch (IOException e) {
			ui.showError("Could not clear history: " + e.getMessage());
		}
		refreshHistory();
	}

	/** Export settings and results of the latest finished run to a CSV file. */
	public void exportResults(Path file) {
		if (lastResults == null || lastConfig == null) {
			ui.showError("Finish a simulation run first.");
			return;
		}
		try {
			ResultsCsv.write(file, lastConfig, lastResults);
			ui.showMessage("Results saved to " + file.getFileName());
		} catch (IOException e) {
			ui.showError("Could not save file: " + e.getMessage());
		}
	}

	public boolean hasResults() { return lastResults != null; }

	private void refreshScenarioNames() {
		try {
			ui.showScenarioNames(scenarios.listNames());
		} catch (IOException e) {
			ui.showError("Could not read scenarios: " + e.getMessage());
		}
	}

	private void refreshHistory() {
		try {
			ui.showHistory(history.loadAll());
		} catch (IOException e) {
			ui.showError("Could not read run history: " + e.getMessage());
		}
	}

	/** Receives events from the simulation thread and forwards them to the view and the repositories. */
	private class RunnerListener implements ISimulatorUI {
		@Override public void showSnapshot(simu.model.FacilitySnapshot s) { ui.showSnapshot(s); }
		@Override public void showError(String m) { ui.showError(m); }
		@Override public void showMessage(String m) { ui.showMessage(m); }
		@Override public void showConfig(SimulationConfig c) { ui.showConfig(c); }
		@Override public void showScenarioNames(List<String> n) { ui.showScenarioNames(n); }
		@Override public void showHistory(List<RunRecord> h) { ui.showHistory(h); }

		@Override
		public void showResults(SimulationResults r) {
			lastResults = r;
			try {
				history.append(RunRecord.of(lastConfig.getName(), r));
			} catch (IOException e) {
				ui.showError("Could not save to run history: " + e.getMessage());
			}
			ui.showResults(r);
			refreshHistory();
		}

		@Override
		public void setRunState(RunState s) {
			state = s;
			ui.setRunState(s);
		}
	}
}
