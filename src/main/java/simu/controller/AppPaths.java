package simu.controller;

import java.nio.file.Path;

/** Where the program keeps its data files (scenarios and run history), next to where it was started. */
public final class AppPaths {
	private AppPaths() { }

	public static Path dataFolder() { return Path.of(System.getProperty("user.dir"), "data"); }
	public static Path scenarioFolder() { return dataFolder().resolve("scenarios"); }
	public static Path historyFile() { return dataFolder().resolve("run_history.csv"); }
}
