package simu.persistence;

import simu.model.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Exports the settings and the results of one run to a CSV file (separator ';', decimal point). */
public final class ResultsCsv {
	private ResultsCsv() { }

	public static void write(Path file, SimulationConfig c, SimulationResults r) throws IOException {
		try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8))) {
			w.println("section;key;value");
			w.println(row("config", "scenario", c.getName()));
			w.println(row("config", "duration_min", c.getDuration()));
			w.println(row("config", "seed", c.getSeed()));
			w.println(row("config", "arrival", c.getArrival().toString()));
			w.println(row("config", "batch_min_kg", c.getMinQuantity()));
			w.println(row("config", "batch_max_kg", c.getMaxQuantity()));
			for (int i = 0; i < c.getMix().length; i++)
				w.println(row("config", "share_" + WasteType.values()[i].getLabel(), c.getMix()[i]));
			for (int i = 0; i < c.getStorageCapacity().length; i++)
				w.println(row("config", "storage_kg_" + WasteType.values()[i].getLabel(), c.getStorageCapacity()[i]));
			for (StationConfig s : c.getStations()) {
				w.println(row("config", s.getName() + "_servers", s.getServers()));
				w.println(row("config", s.getName() + "_time", s.getTime().toString()));
			}
			w.println(row("config", "breakdown_mtbf_min", c.getBreakdownMtbf()));
			w.println(row("config", "repair_mean_min", c.getRepairMean()));

			w.println(row("result", "batches_received", r.batchesReceived));
			w.println(row("result", "batches_dispatched", r.batchesDispatched));
			w.println(row("result", "batches_rejected", r.batchesRejected));
			w.println(row("result", "received_kg", r.receivedKg));
			w.println(row("result", "processed_kg", r.processedKg));
			w.println(row("result", "dispatched_kg", r.dispatchedKg));
			w.println(row("result", "rejected_kg", r.rejectedKg));
			w.println(row("result", "remaining_kg", r.remainingKg));
			w.println(row("result", "mean_time_in_system_min", r.meanTimeInSystem));
			w.println(row("result", "throughput_kg_per_min", r.throughputKgPerMin));
			w.println(row("result", "recovery_rate", r.recoveryRate));
			for (StationResult s : r.stations) {
				w.println(row("station", s.getName() + "_served", s.getServed()));
				w.println(row("station", s.getName() + "_utilization", s.getUtilization()));
				w.println(row("station", s.getName() + "_mean_wait_min", s.getMeanWait()));
				w.println(row("station", s.getName() + "_mean_queue", s.getMeanQueueLength()));
				w.println(row("station", s.getName() + "_max_queue", s.getMaxQueue()));
				w.println(row("station", s.getName() + "_blocked_share", s.getBlockedShare()));
				w.println(row("station", s.getName() + "_down_share", s.getDownShare()));
			}
			for (StorageResult s : r.storages) {
				w.println(row("storage", s.getName() + "_max_kg", s.getMaxLevel()));
				w.println(row("storage", s.getName() + "_mean_kg", s.getMeanLevel()));
				w.println(row("storage", s.getName() + "_full_share", s.getFullShare()));
			}
		}
	}

	private static String row(String section, String key, String v) { return section + ";" + key + ";" + v.replace(';', ','); }
	private static String row(String section, String key, double v) { return section + ";" + key + ";" + String.format(Locale.US, "%.4f", v); }
	private static String row(String section, String key, long v) { return section + ";" + key + ";" + v; }
}
