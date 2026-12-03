package simu.persistence;

import simu.model.DistributionSpec.Kind;
import simu.model.SimulationConfig;

import java.io.IOException;

/** Example scenarios created on the first start, so a new user has something to try and compare. */
public final class DefaultScenarios {
	public static final String DEFAULT_NAME = "Normal shift";

	private DefaultScenarios() { }

	/** Write the example scenarios if the repository is empty. */
	public static void installIfEmpty(ScenarioRepository repo) throws IOException {
		if (!repo.listNames().isEmpty()) return;

		repo.save(DEFAULT_NAME, new SimulationConfig());

		SimulationConfig rush = new SimulationConfig();
		rush.getArrival().setMean(3);
		repo.save("Rush hour (twice the waste)", rush);

		SimulationConfig fixed = new SimulationConfig();
		fixed.getArrival().setMean(3);
		fixed.getStation(SimulationConfig.PLASTIC).setServers(2);
		fixed.getStation(SimulationConfig.SORTING).setServers(2);
		fixed.getStation(SimulationConfig.DISPATCH).setServers(2);      // a second truck: otherwise Dispatch becomes the bottleneck
		repo.save("Rush hour with extra machines", fixed);

		SimulationConfig small = new SimulationConfig();
		for (int i = 0; i < 4; i++) small.getStorageCapacity()[i] = 2500;
		small.getStation(SimulationConfig.DISPATCH).getTime().setMean(9);
		small.getStation(SimulationConfig.DISPATCH).getTime().setSpread(2);
		repo.save("Small storage, slow trucks", small);

		SimulationConfig glass = new SimulationConfig();
		glass.getMix()[0] = 15; glass.getMix()[1] = 15; glass.getMix()[2] = 50; glass.getMix()[3] = 10; glass.getMix()[4] = 10;
		repo.save("Glass-heavy material mix", glass);

		SimulationConfig breakdowns = new SimulationConfig();
		breakdowns.setBreakdownMtbf(120);
		breakdowns.setRepairMean(30);
		repo.save("Machine breakdowns", breakdowns);

		SimulationConfig bursty = new SimulationConfig();
		bursty.setArrival(new simu.model.DistributionSpec(Kind.ERLANG, 5, 1));
		bursty.setSeed(42);
		repo.save("Repeatable run (seed 42)", bursty);
	}
}
