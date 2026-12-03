package simu.persistence;

import simu.model.SimulationConfig;

import java.io.IOException;
import java.util.List;

/**
 * Storage of named scenarios (saved sets of simulation parameters).
 * The GUI and controller depend only on this interface, so the file implementation
 * could be replaced by a database one without touching them.
 */
public interface ScenarioRepository {
	/** Names of all saved scenarios in alphabetical order. */
	List<String> listNames() throws IOException;

	/** @throws IOException if the scenario does not exist or cannot be read */
	SimulationConfig load(String name) throws IOException;

	/** Create or overwrite a scenario. */
	void save(String name, SimulationConfig config) throws IOException;

	void delete(String name) throws IOException;
}
