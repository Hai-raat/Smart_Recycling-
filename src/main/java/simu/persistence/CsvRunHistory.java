package simu.persistence;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Run history in one CSV file (separator ';', decimal point), which also opens in a spreadsheet. */
public class CsvRunHistory implements RunHistory {
	private static final String HEADER =
			"timestamp;scenario;duration_min;batches;received_kg;dispatched_kg;rejected_kg;recovery_rate;mean_time_in_system;bottleneck;bottleneck_utilization";
	private final Path file;

	public CsvRunHistory(Path file) { this.file = file; }

	@Override
	public void append(RunRecord r) throws IOException {
		if (file.getParent() != null) Files.createDirectories(file.getParent());
		boolean isNew = !Files.exists(file) || Files.size(file) == 0;
		try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.APPEND))) {
			if (isNew) w.println(HEADER);
			w.println(String.join(";", r.timestamp(), clean(r.scenario()), f(r.durationMin()),
					Integer.toString(r.batchesReceived()), f(r.receivedKg()), f(r.dispatchedKg()), f(r.rejectedKg()),
					f(r.recoveryRate()), f(r.meanTimeInSystem()), clean(r.bottleneck()), f(r.bottleneckUtilization())));
		}
	}

	@Override
	public List<RunRecord> loadAll() throws IOException {
		List<RunRecord> list = new ArrayList<>();
		if (!Files.exists(file)) return list;
		List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
		for (int i = 1; i < lines.size(); i++) {       // line 0 is the header
			String[] p = lines.get(i).split(";", -1);
			if (p.length < 11) continue;               // skip damaged lines instead of failing
			try {
				list.add(new RunRecord(p[0], p[1], Double.parseDouble(p[2]), Integer.parseInt(p[3]),
						Double.parseDouble(p[4]), Double.parseDouble(p[5]), Double.parseDouble(p[6]),
						Double.parseDouble(p[7]), Double.parseDouble(p[8]), p[9], Double.parseDouble(p[10])));
			} catch (NumberFormatException e) {
				// ignore a line that cannot be read
			}
		}
		return list;
	}

	@Override
	public void clear() throws IOException { Files.deleteIfExists(file); }

	private static String f(double v) { return String.format(Locale.US, "%.4f", v); }
	private static String clean(String s) { return s.replace(';', ',').replace('\n', ' '); }
}
