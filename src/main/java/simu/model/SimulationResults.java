package simu.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Results of one finished run. Plain data: it moves from the model to the view through the controller. */
public class SimulationResults {
	public double endTime;
	public int batchesReceived, batchesDispatched, batchesRejected, batchesRemaining;
	public double receivedKg, processedKg, dispatchedKg, rejectedKg, remainingKg;
	public double meanTimeInSystem;       // finished batches (dispatched or rejected)
	public double throughputKgPerMin;     // dispatched kg per simulated minute
	public double recoveryRate;           // dispatched / received
	public final List<StationResult> stations = new ArrayList<>();
	public final List<StorageResult> storages = new ArrayList<>();
	/** Samples over time: {simulated minute, batches waiting in queues, batches in the facility}. */
	public final List<double[]> timeSeries = new ArrayList<>();

	/** The service point with the highest utilization: the likely bottleneck. */
	public StationResult getBottleneck() {
		return stations.stream().max(java.util.Comparator.comparingDouble(StationResult::getUtilization)).orElse(null);
	}

	/** Plain-text report (used by the text version and for debugging). */
	public String toText() {
		Locale l = Locale.US;
		StringBuilder sb = new StringBuilder();
		sb.append(String.format(l, "Simulation ended at %.1f min%n", endTime));
		sb.append(String.format(l, "Batches received %d | dispatched %d | rejected %d | still in facility %d%n",
				batchesReceived, batchesDispatched, batchesRejected, batchesRemaining));
		sb.append(String.format(l, "Waste received %.1f t | processed %.1f t | dispatched %.1f t | rejected %.1f t | remaining %.1f t%n",
				receivedKg / 1000, processedKg / 1000, dispatchedKg / 1000, rejectedKg / 1000, remainingKg / 1000));
		sb.append(String.format(l, "Mean time in system %.1f min | throughput %.1f kg/min | recovery rate %.1f %%%n%n",
				meanTimeInSystem, throughputKgPerMin, recoveryRate * 100));
		sb.append(String.format(l, "%-10s %3s %7s %6s %9s %7s %6s %8s %6s%n",
				"Station", "n", "served", "util", "meanWait", "meanQ", "maxQ", "blocked", "down"));
		for (StationResult s : stations) {
			sb.append(String.format(l, "%-10s %3d %7d %5.0f%% %9.2f %7.2f %6d %7.0f%% %5.0f%%%n",
					s.getName(), s.getServers(), s.getServed(), s.getUtilization() * 100, s.getMeanWait(),
					s.getMeanQueueLength(), s.getMaxQueue(), s.getBlockedShare() * 100, s.getDownShare() * 100));
		}
		sb.append(String.format(l, "%n%-18s %9s %9s %9s %8s%n", "Storage", "end (t)", "max (t)", "mean (t)", "full"));
		for (StorageResult s : storages) {
			sb.append(String.format(l, "%-18s %9.1f %9.1f %9.1f %7.0f%%%n", s.getName(),
					s.getEndLevel() / 1000, s.getMaxLevel() / 1000, s.getMeanLevel() / 1000, s.getFullShare() * 100));
		}
		return sb.toString();
	}
}
