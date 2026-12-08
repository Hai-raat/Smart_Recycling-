package simu.textui;

import org.junit.jupiter.api.Test;
import simu.model.SimulationConfig;
import simu.persistence.FileScenarioRepository;

import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.*;


class TextSimulatorTest {
	private FileScenarioRepository repoWithOneScenario() throws IOException {
		FileScenarioRepository repo = new FileScenarioRepository(Files.createTempDirectory("console-test"));
		SimulationConfig rush = new SimulationConfig();
		rush.getArrival().setMean(3);
		repo.save("Rush hour", rush);
		return repo;
	}

	@Test
	void noArgumentsGivesDefaultSettings() throws IOException {
		SimulationConfig c = TextSimulator.chooseConfig(new String[0], repoWithOneScenario());
		assertEquals(new SimulationConfig().getArrival().getMean(), c.getArrival().getMean(), 1e-9);
	}

	@Test
	void scenarioIsLoadedByName() throws IOException {
		SimulationConfig c = TextSimulator.chooseConfig(new String[] {"rush hour"}, repoWithOneScenario());
		assertEquals("Rush hour", c.getName());
		assertEquals(3, c.getArrival().getMean(), 1e-9);
	}

	@Test
	void seedArgumentReplacesTheSeed() throws IOException {
		SimulationConfig c = TextSimulator.chooseConfig(new String[] {"Rush hour", "42"}, repoWithOneScenario());
		assertEquals(42, c.getSeed());
	}

	@Test
	void unknownScenarioIsRejected() {
		assertThrows(IllegalArgumentException.class,
				() -> TextSimulator.chooseConfig(new String[] {"Does not exist"}, repoWithOneScenario()));
	}

	@Test
	void seedMustBeAWholeNumber() {
		assertThrows(IllegalArgumentException.class,
				() -> TextSimulator.chooseConfig(new String[] {"Rush hour", "abc"}, repoWithOneScenario()));
	}

	@Test
	void headerNamesTheScenarioAndSeed() {
		SimulationConfig c = new SimulationConfig();
		c.setName("Normal shift");
		c.setSeed(42);
		String h = TextSimulator.header(c);
		assertTrue(h.contains("Normal shift"));
		assertTrue(h.contains("480 min"));
		assertTrue(h.contains("42 (repeatable run)"));
	}
}
