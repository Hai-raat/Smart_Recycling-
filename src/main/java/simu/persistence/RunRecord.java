package simu.persistence;

import simu.model.SimulationResults;
import simu.model.StationResult;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** One line of the run history: the main numbers of a finished run, for comparing scenarios. */
public record RunRecord(String timestamp, String scenario, double durationMin, int batchesReceived,
		double receivedKg, double dispatchedKg, double rejectedKg, double recoveryRate,
		double meanTimeInSystem, String bottleneck, double bottleneckUtilization) {

	private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	public static RunRecord of(String scenario, SimulationResults r) {
		StationResult b = r.getBottleneck();
		return new RunRecord(LocalDateTime.now().format(FORMAT), scenario, r.endTime, r.batchesReceived,
				r.receivedKg, r.dispatchedKg, r.rejectedKg, r.recoveryRate, r.meanTimeInSystem,
				b == null ? "-" : b.getName(), b == null ? 0 : b.getUtilization());
	}
}
