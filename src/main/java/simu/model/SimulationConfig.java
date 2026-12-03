package simu.model;

import simu.model.DistributionSpec.Kind;

/**
 * All values the user can set before a run (the "feeds" of the conceptual model).
 * A plain data object: the view fills it in, the controller passes it to the model,
 * the repository stores it as a scenario.
 */
public class SimulationConfig {
	public static final String[] STATION_NAMES = {
		"Reception", "Weighing", "Sorting", "Plastic", "Paper", "Glass", "Metal", "Reject", "Dispatch"
	};
	public static final int RECEPTION = 0, WEIGHING = 1, SORTING = 2, PLASTIC = 3, PAPER = 4,
			GLASS = 5, METAL = 6, REJECT = 7, DISPATCH = 8;

	private String name = "Default";
	private double duration = 480;                  // simulated minutes (one 8 h shift)
	private long seed = 0;                          // 0 = a different random run every time
	private DistributionSpec arrival = new DistributionSpec(Kind.EXPONENTIAL, 5, 1);
	private double minQuantity = 200;               // kg per batch
	private double maxQuantity = 1500;
	private double[] mix = {30, 30, 15, 15, 10};    // plastic, paper, glass, metal, contaminated (relative)
	private double[] storageCapacity = {6000, 6000, 6000, 6000};   // kg per material
	private final StationConfig[] stations = new StationConfig[STATION_NAMES.length];
	private double breakdownMtbf = 0;               // mean minutes between breakdowns, 0 = off
	private double repairMean = 20;                 // mean repair time in minutes

	public SimulationConfig() {
		int[] servers = {1, 1, 1, 1, 1, 1, 1, 1, 1};
		DistributionSpec[] times = {
			new DistributionSpec(Kind.NORMAL, 1.5, 0.4),     // reception
			new DistributionSpec(Kind.NORMAL, 1.0, 0.3),     // weighing
			new DistributionSpec(Kind.NORMAL, 3.0, 1.0),     // sorting
			new DistributionSpec(Kind.ERLANG, 9.0, 4),       // plastic
			new DistributionSpec(Kind.NORMAL, 7.0, 2.0),     // paper
			new DistributionSpec(Kind.LOGNORMAL, 8.0, 3.0),  // glass
			new DistributionSpec(Kind.UNIFORM, 8.0, 3.0),    // metal
			new DistributionSpec(Kind.NORMAL, 3.0, 1.0),     // reject
			new DistributionSpec(Kind.NORMAL, 4.0, 1.0)      // dispatch
		};
		for (int i = 0; i < stations.length; i++) stations[i] = new StationConfig(STATION_NAMES[i], servers[i], times[i]);
	}

	// ---- accessors
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public double getDuration() { return duration; }
	public void setDuration(double duration) { this.duration = duration; }
	public long getSeed() { return seed; }
	public void setSeed(long seed) { this.seed = seed; }
	public DistributionSpec getArrival() { return arrival; }
	public void setArrival(DistributionSpec arrival) { this.arrival = arrival; }
	public double getMinQuantity() { return minQuantity; }
	public void setMinQuantity(double v) { minQuantity = v; }
	public double getMaxQuantity() { return maxQuantity; }
	public void setMaxQuantity(double v) { maxQuantity = v; }
	public double[] getMix() { return mix; }
	public double[] getStorageCapacity() { return storageCapacity; }
	public StationConfig[] getStations() { return stations; }
	public StationConfig getStation(int i) { return stations[i]; }
	public double getBreakdownMtbf() { return breakdownMtbf; }
	public void setBreakdownMtbf(double v) { breakdownMtbf = v; }
	public double getRepairMean() { return repairMean; }
	public void setRepairMean(double v) { repairMean = v; }

	/** Deep copy, so a running simulation is not affected by later edits in the GUI. */
	public SimulationConfig copy() {
		SimulationConfig c = new SimulationConfig();
		c.name = name; c.duration = duration; c.seed = seed; c.arrival = arrival.copy();
		c.minQuantity = minQuantity; c.maxQuantity = maxQuantity;
		c.mix = mix.clone(); c.storageCapacity = storageCapacity.clone();
		for (int i = 0; i < stations.length; i++) c.stations[i] = stations[i].copy();
		c.breakdownMtbf = breakdownMtbf; c.repairMean = repairMean;
		return c;
	}

	/** @throws IllegalArgumentException with a user-readable message if some value is invalid */
	public void validate() {
		if (!(duration > 0)) throw new IllegalArgumentException("Simulation duration must be positive");
		arrival.validate("Arrival interval");
		if (!(minQuantity > 0) || maxQuantity < minQuantity)
			throw new IllegalArgumentException("Batch size: minimum must be positive and not larger than the maximum");
		double sum = 0;
		for (double p : mix) {
			if (p < 0) throw new IllegalArgumentException("Material shares cannot be negative");
			sum += p;
		}
		if (!(sum > 0)) throw new IllegalArgumentException("At least one material share must be positive");
		for (int i = 0; i < storageCapacity.length; i++) {
			if (storageCapacity[i] < maxQuantity)
				throw new IllegalArgumentException("Storage capacity of " + WasteType.values()[i].getLabel()
						+ " must be at least the largest batch (" + (long) maxQuantity + " kg)");
		}
		for (StationConfig s : stations) {
			if (s.getServers() < 1) throw new IllegalArgumentException(s.getName() + ": capacity must be at least 1");
			s.getTime().validate(s.getName() + " time");
		}
		if (breakdownMtbf < 0) throw new IllegalArgumentException("Time between breakdowns cannot be negative");
		if (breakdownMtbf > 0 && !(repairMean > 0)) throw new IllegalArgumentException("Repair time must be positive");
	}
}
