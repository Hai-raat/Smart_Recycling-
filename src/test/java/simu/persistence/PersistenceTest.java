package simu.persistence;

import org.junit.jupiter.api.Test;
import simu.framework.Trace;
import simu.model.DistributionSpec.Kind;
import simu.model.MyEngine;
import simu.model.SimulationConfig;
import simu.model.SimulationResults;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PersistenceTest {
	private Path temp() throws IOException { return Files.createTempDirectory("recycling-test"); }

	@Test
	void scenarioSurvivesSaveAndLoad() throws IOException {
		FileScenarioRepository repo = new FileScenarioRepository(temp());
		SimulationConfig c = new SimulationConfig();
		c.setDuration(777);
		c.setSeed(99);
		c.getArrival().setKind(Kind.ERLANG);
		c.getArrival().setSpread(3);
		c.getStation(3).setServers(4);
		c.getStation(5).getTime().setKind(Kind.UNIFORM);
		c.getMix()[2] = 55;
		c.getStorageCapacity()[1] = 9999;
		c.setBreakdownMtbf(88);
		repo.save("My test", c);

		SimulationConfig l = repo.load("My test");
		assertEquals(777, l.getDuration(), 0);
		assertEquals(99, l.getSeed());
		assertEquals(Kind.ERLANG, l.getArrival().getKind());
		assertEquals(3, l.getArrival().getSpread(), 0);
		assertEquals(4, l.getStation(3).getServers());
		assertEquals(Kind.UNIFORM, l.getStation(5).getTime().getKind());
		assertEquals(55, l.getMix()[2], 0);
		assertEquals(9999, l.getStorageCapacity()[1], 0);
		assertEquals(88, l.getBreakdownMtbf(), 0);
	}

	@Test
	void listAndDeleteScenarios() throws IOException {
		FileScenarioRepository repo = new FileScenarioRepository(temp());
		assertTrue(repo.listNames().isEmpty());
		repo.save("b", new SimulationConfig());
		repo.save("A", new SimulationConfig());
		assertEquals(List.of("A", "b"), repo.listNames());
		repo.delete("A");
		assertEquals(List.of("b"), repo.listNames());
		assertThrows(IOException.class, () -> repo.load("A"));
	}

	@Test
	void unsafeCharactersInNamesAreReplaced() throws IOException {
		FileScenarioRepository repo = new FileScenarioRepository(temp());
		repo.save("../evil/name", new SimulationConfig());
		assertEquals(1, repo.listNames().size());
		assertThrows(IllegalArgumentException.class, () -> repo.save("   ", new SimulationConfig()));
	}

	@Test
	void ordinaryPunctuationInNamesIsKept() throws IOException {
		FileScenarioRepository repo = new FileScenarioRepository(temp());
		repo.save("Rush hour (twice the waste), v1.2", new SimulationConfig());
		assertEquals(List.of("Rush hour (twice the waste), v1.2"), repo.listNames());
	}

	@Test
	void defaultScenariosAreInstalledOnceAndAreValid() throws IOException {
		FileScenarioRepository repo = new FileScenarioRepository(temp());
		DefaultScenarios.installIfEmpty(repo);
		int n = repo.listNames().size();
		assertTrue(n >= 5);
		for (String name : repo.listNames()) repo.load(name).validate();
		DefaultScenarios.installIfEmpty(repo);
		assertEquals(n, repo.listNames().size());
	}

	@Test
	void runHistoryAppendsAndReloads() throws IOException {
		Trace.setTraceLevel(Trace.Level.ERR);
		MyEngine e = new MyEngine(new SimulationConfig());
		e.run();
		SimulationResults r = e.getResults();
		CsvRunHistory h = new CsvRunHistory(temp().resolve("history.csv"));
		assertTrue(h.loadAll().isEmpty());
		h.append(RunRecord.of("first", r));
		h.append(RunRecord.of("second; with semicolon", r));
		List<RunRecord> all = h.loadAll();
		assertEquals(2, all.size());
		assertEquals("first", all.get(0).scenario());
		assertEquals(r.receivedKg, all.get(0).receivedKg(), 0.001);
		h.clear();
		assertTrue(h.loadAll().isEmpty());
	}

	@Test
	void resultsExportWritesAFile() throws IOException {
		Trace.setTraceLevel(Trace.Level.ERR);
		SimulationConfig c = new SimulationConfig();
		MyEngine e = new MyEngine(c);
		e.run();
		Path f = temp().resolve("out.csv");
		ResultsCsv.write(f, c, e.getResults());
		String text = Files.readString(f);
		assertTrue(text.startsWith("section;key;value"));
		assertTrue(text.contains("result;recovery_rate;"));
	}
}
