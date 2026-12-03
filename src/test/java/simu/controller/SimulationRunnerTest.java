package simu.controller;

import org.junit.jupiter.api.Test;
import simu.framework.Trace;
import simu.model.*;
import simu.persistence.RunRecord;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

class SimulationRunnerTest {

	/** A view that only records what the controller sends. */
	private static class FakeUI implements ISimulatorUI {
		final List<FacilitySnapshot> snapshots = new CopyOnWriteArrayList<>();
		volatile SimulationResults results;
		volatile RunState state = RunState.IDLE;
		volatile String error;
		@Override public void showConfig(SimulationConfig c) { }
		@Override public void showScenarioNames(List<String> n) { }
		@Override public void showSnapshot(FacilitySnapshot s) { snapshots.add(s); }
		@Override public void showResults(SimulationResults r) { results = r; }
		@Override public void showHistory(List<RunRecord> h) { }
		@Override public void setRunState(RunState s) { state = s; }
		@Override public void showError(String m) { error = m; }
		@Override public void showMessage(String m) { }
	}

	private static void waitUntil(java.util.function.BooleanSupplier c, long ms) throws InterruptedException {
		long end = System.currentTimeMillis() + ms;
		while (!c.getAsBoolean() && System.currentTimeMillis() < end) Thread.sleep(10);
	}

	@Test
	void maxSpeedRunFinishesAndDeliversResults() throws Exception {
		Trace.setTraceLevel(Trace.Level.ERR);
		FakeUI ui = new FakeUI();
		SimulationRunner r = new SimulationRunner(new MyEngine(new SimulationConfig()), ui);
		r.setSpeed(SimulationRunner.MAX_SPEED);
		Thread t = new Thread(r);
		t.start();
		waitUntil(() -> ui.state == RunState.FINISHED, 10000);
		assertEquals(RunState.FINISHED, ui.state);
		assertNotNull(ui.results);
		assertTrue(ui.snapshots.get(ui.snapshots.size() - 1).finished());
		assertNull(ui.error);
	}

	@Test
	void pauseStopsTimeAndStepAdvancesOneEvent() throws Exception {
		Trace.setTraceLevel(Trace.Level.ERR);
		FakeUI ui = new FakeUI();
		SimulationRunner r = new SimulationRunner(new MyEngine(new SimulationConfig()), ui);
		r.setSpeed(1);
		Thread t = new Thread(r);
		t.start();
		waitUntil(() -> ui.state == RunState.RUNNING, 3000);
		r.pause();
		Thread.sleep(300);
		double paused = ui.snapshots.get(ui.snapshots.size() - 1).time();
		Thread.sleep(400);
		assertEquals(paused, ui.snapshots.get(ui.snapshots.size() - 1).time(), 1e-9);

		r.step();
		waitUntil(() -> ui.snapshots.get(ui.snapshots.size() - 1).time() > paused, 3000);
		double afterStep = ui.snapshots.get(ui.snapshots.size() - 1).time();
		assertTrue(afterStep > paused);
		Thread.sleep(300);
		assertEquals(afterStep, ui.snapshots.get(ui.snapshots.size() - 1).time(), 1e-9);   // still paused

		r.stop();
		t.join(2000);
		assertFalse(t.isAlive());
		assertNull(ui.results);                 // a stopped run produces no results
	}

	@Test
	void speedCanBeChangedWhileRunning() throws Exception {
		Trace.setTraceLevel(Trace.Level.ERR);
		FakeUI ui = new FakeUI();
		SimulationRunner r = new SimulationRunner(new MyEngine(new SimulationConfig()), ui);
		r.setSpeed(0.25);
		Thread t = new Thread(r);
		t.start();
		Thread.sleep(300);
		r.setSpeed(SimulationRunner.MAX_SPEED);       // speed up: must now finish quickly
		waitUntil(() -> ui.state == RunState.FINISHED, 10000);
		assertEquals(RunState.FINISHED, ui.state);
	}

	@Test
	void breakingAMachineWhileRunningShowsInTheSnapshot() throws Exception {
		Trace.setTraceLevel(Trace.Level.ERR);
		FakeUI ui = new FakeUI();
		SimulationRunner r = new SimulationRunner(new MyEngine(new SimulationConfig()), ui);
		r.setSpeed(1);
		Thread t = new Thread(r);
		t.start();
		waitUntil(() -> ui.state == RunState.RUNNING, 3000);
		r.pause();
		Thread.sleep(100);
		r.toggleBreakdown(SimulationConfig.PLASTIC);
		FacilitySnapshot last = ui.snapshots.get(ui.snapshots.size() - 1);
		assertEquals(StationState.DOWN, last.stations()[SimulationConfig.PLASTIC].state());
		r.stop();
		t.join(2000);
	}
}
