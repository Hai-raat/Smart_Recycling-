package simu.persistence;

import simu.model.SimulationConfig;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

/** Stores each scenario as a small text file ({@code name.properties}) in one folder. */
public class FileScenarioRepository implements ScenarioRepository {
	private static final String EXT = ".properties";
	private final Path folder;

	public FileScenarioRepository(Path folder) { this.folder = folder; }

	/** Make a name safe to use as a file name. */
	static String safe(String name) {
		String s = name == null ? "" : name.trim().replaceAll("[^\\p{L}\\p{N} _(),.-]", "_");
		if (s.isEmpty()) throw new IllegalArgumentException("Scenario name cannot be empty");
		return s;
	}

	private Path fileOf(String name) { return folder.resolve(safe(name) + EXT); }

	@Override
	public List<String> listNames() throws IOException {
		if (!Files.isDirectory(folder)) return new ArrayList<>();
		List<String> names = new ArrayList<>();
		try (Stream<Path> files = Files.list(folder)) {
			files.map(f -> f.getFileName().toString())
				 .filter(n -> n.endsWith(EXT))
				 .forEach(n -> names.add(n.substring(0, n.length() - EXT.length())));
		}
		Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
		return names;
	}

	@Override
	public SimulationConfig load(String name) throws IOException {
		Properties p = new Properties();
		try (Reader r = Files.newBufferedReader(fileOf(name), StandardCharsets.UTF_8)) {
			p.load(r);
		}
		return ConfigProperties.fromProperties(safe(name), p);
	}

	@Override
	public void save(String name, SimulationConfig config) throws IOException {
		Files.createDirectories(folder);
		try (Writer w = Files.newBufferedWriter(fileOf(name), StandardCharsets.UTF_8)) {
			ConfigProperties.toProperties(config).store(w, "Smart Recycling Facility Simulator scenario: " + safe(name));
		}
	}

	@Override
	public void delete(String name) throws IOException { Files.deleteIfExists(fileOf(name)); }
}
