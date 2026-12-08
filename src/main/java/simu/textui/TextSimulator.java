package simu.textui;

import simu.controller.AppPaths;
import simu.framework.Trace;
import simu.model.MyEngine;
import simu.model.SimulationConfig;
import simu.persistence.FileScenarioRepository;
import simu.persistence.ScenarioRepository;

import java.io.IOException;
import java.util.List;

/**
 * Command-line version of the simulator: same model, no GUI.
 *
 * <p>Usage: {@code TextSimulator ["scenario name"] [seed]}</p>
 * <ul>
 *   <li>no arguments: runs the default settings</li>
 *   <li>scenario name: loads a saved scenario from {@code data/scenarios}, for example "Rush hour (twice the waste)"</li>
 *   <li>seed: replaces the scenario's seed (0 = a different run every time, any other number repeats the same run)</li>
 * </ul>
 * Set {@code Trace.Level.INFO} for a full event trace.
 */
public class TextSimulator {
	public static void main(String[] args) {
		Trace.setTraceLevel(Trace.Level.WAR);
		SimulationConfig config;
		try {
			config = chooseConfig(args, new FileScenarioRepository(AppPaths.scenarioFolder()));
		} catch (IOException | IllegalArgumentException e) {
			System.err.println("Could not start: " + e.getMessage());
			System.err.println("Usage: TextSimulator [\"scenario name\"] [seed]");
			return;
		}
		System.out.println(header(config));
		MyEngine engine = new MyEngine(config);
		engine.run();
		System.out.println(engine.getResults().toText());
	}

	/**
	 * Pick the settings from the command-line arguments.
	 *
	 * @param args  optional scenario name, then optional seed
	 * @param repo  where the saved scenarios are
	 * @return the default settings, or the named scenario, with the seed replaced if one was given
	 * @throws IllegalArgumentException if the scenario does not exist or the seed is not a whole number
	 */
	static SimulationConfig chooseConfig(String[] args, ScenarioRepository repo) throws IOException {
		SimulationConfig config;
		if (args.length >= 1) {
			List<String> names = repo.listNames();
			String found = null;
			for (String n : names) if (n.equalsIgnoreCase(args[0].trim())) found = n;
			if (found == null) throw new IllegalArgumentException("No scenario called \"" + args[0] + "\". Saved scenarios: " + names);
			config = repo.load(found);
		} else {
			config = new SimulationConfig();
		}
		if (args.length >= 2) {
			try {
				config.setSeed(Long.parseLong(args[1].trim()));
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("Seed must be a whole number, got \"" + args[1] + "\"");
			}
		}
		return config;
	}

	/** A few lines that say which settings the run uses, printed before the results. */
	static String header(SimulationConfig config) {
		String seed = config.getSeed() == 0 ? "0 (a different run every time)" : config.getSeed() + " (repeatable run)";
		return "=== Smart Recycling Facility Simulator (console) ===\n"
				+ "Scenario  : " + config.getName() + "\n"
				+ "Run length: " + Math.round(config.getDuration()) + " min\n"
				+ "Seed      : " + seed + "\n";
	}
}
