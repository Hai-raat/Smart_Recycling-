package simu.controller;

import simu.model.FacilitySnapshot;
import simu.model.SimulationConfig;
import simu.model.SimulationResults;
import simu.persistence.RunRecord;

import java.util.List;

/**
 * What the controller needs from a view. It contains no JavaFX types, so the controller does not
 * depend on the GUI toolkit. Methods may be called from the simulation thread, so a JavaFX
 * implementation must hand the data over to the JavaFX thread itself.
 */
public interface ISimulatorUI {
	/** Show parameter values in the input fields (model to view). */
	void showConfig(SimulationConfig config);

	/** Names of the saved scenarios. */
	void showScenarioNames(List<String> names);

	/** The facility changed: draw this picture (called often while running). */
	void showSnapshot(FacilitySnapshot snapshot);

	/** The run has finished: show its results. */
	void showResults(SimulationResults results);

	/** All finished runs so far, for comparison. */
	void showHistory(List<RunRecord> history);

	/** Run state changed. */
	void setRunState(RunState state);

	/** Tell the user about a problem. */
	void showError(String message);

	/** Tell the user something that is not a problem. */
	void showMessage(String message);
}
