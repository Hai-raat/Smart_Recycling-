package simu.model;

import org.junit.jupiter.api.Test;
import simu.framework.Trace;

import static org.junit.jupiter.api.Assertions.*;

class MyEngineTest {
	private SimulationResults run(SimulationConfig c) {
		Trace.setTraceLevel(Trace.Level.ERR);
		MyEngine e = new MyEngine(c);
		e.run();
		return e.getResults();
	}

	private SimulationConfig seeded(long seed) {
		SimulationConfig c = new SimulationConfig();
		c.setSeed(seed);
		return c;
	}

	@Test
	void stepWithEmptyEventListEndsTheRunInsteadOfCrashing() {
		Trace.setTraceLevel(Trace.Level.ERR);
		SimulationConfig c = seeded(3);
		MyEngine e = new MyEngine(c) {
			@Override protected void initialize() { /* schedule nothing: the event list stays empty */ }
		};
		assertFalse(e.step());
		assertTrue(e.isFinished());
		assertEquals(c.getDuration(), e.getTime(), 1e-9);
	}

	@Test
	void massBalanceHolds() {
		SimulationResults r = run(seeded(42));
		assertTrue(r.batchesReceived > 0);
		assertEquals(r.receivedKg, r.dispatchedKg + r.rejectedKg + r.remainingKg, 1e-6);
		assertEquals(r.batchesReceived, r.batchesDispatched + r.batchesRejected + r.batchesRemaining);
	}

	@Test
	void sameSeedGivesSameResult() {
		assertEquals(run(seeded(7)).receivedKg, run(seeded(7)).receivedKg, 1e-9);
		assertEquals(run(seeded(7)).dispatchedKg, run(seeded(7)).dispatchedKg, 1e-9);
	}

	@Test
	void steppingGivesSameResultAsRunning() {
		Trace.setTraceLevel(Trace.Level.ERR);
		MyEngine stepped = new MyEngine(seeded(11));
		int steps = 0;
		while (stepped.step()) steps++;
		stepped.finish();
		assertTrue(steps > 10);
		assertEquals(run(seeded(11)).dispatchedKg, stepped.getResults().dispatchedKg, 1e-9);
	}

	@Test
	void simulationEndsExactlyAtDuration() {
		assertEquals(480, run(seeded(1)).endTime, 1e-9);
	}

	@Test
	void utilizationAndSharesAreWithinBounds() {
		SimulationConfig c = seeded(3);
		c.setBreakdownMtbf(60);
		for (StationResult s : run(c).stations) {
			assertTrue(s.getUtilization() >= 0 && s.getUtilization() <= 1.0001, s.getName());
			assertTrue(s.getBlockedShare() >= 0 && s.getBlockedShare() <= 1.0001, s.getName());
			assertTrue(s.getDownShare() >= 0 && s.getDownShare() <= 1.0001, s.getName());
		}
	}

	@Test
	void fullStorageBlocksProcessingButNeverOverflows() {
		SimulationConfig c = seeded(5);
		for (int i = 0; i < 4; i++) c.getStorageCapacity()[i] = 1500;
		c.getStation(SimulationConfig.DISPATCH).getTime().setMean(20);
		c.getStation(SimulationConfig.DISPATCH).getTime().setSpread(2);
		SimulationResults r = run(c);
		double blocked = 0;
		for (StationResult s : r.stations) blocked += s.getBlockedShare();
		assertTrue(blocked > 0, "some processing station should have been blocked");
		for (StorageResult s : r.storages) assertTrue(s.getMaxLevel() <= 1500 + 1e-9, s.getName());
	}

	@Test
	void breakdownsCreateDowntimeAndNoBreakdownsDoNot() {
		SimulationConfig off = seeded(9);
		for (StationResult s : run(off).stations) assertEquals(0, s.getDownShare(), 1e-12);

		SimulationConfig on = seeded(9);
		on.setBreakdownMtbf(30);
		on.setRepairMean(30);
		double down = 0;
		for (StationResult s : run(on).stations) down += s.getDownShare();
		assertTrue(down > 0);
	}

	@Test
	void moreWasteMeansMoreReceived() {
		SimulationConfig busy = seeded(2);
		busy.getArrival().setMean(2);
		assertTrue(run(busy).receivedKg > run(seeded(2)).receivedKg);
	}

	@Test
	void contaminatedWasteIsRejectedAndRecyclableIsNot() {
		SimulationConfig c = seeded(4);
		c.getMix()[4] = 0;                       // no contaminated waste
		assertEquals(0, run(c).batchesRejected);
		SimulationConfig all = seeded(4);
		for (int i = 0; i < 4; i++) all.getMix()[i] = 0;
		all.getMix()[4] = 100;                   // only contaminated waste
		SimulationResults r = run(all);
		assertEquals(0, r.dispatchedKg, 1e-9);
		assertTrue(r.batchesRejected > 0);
	}

	@Test
	void snapshotReportsMovesAndThenClearsThem() {
		Trace.setTraceLevel(Trace.Level.ERR);
		MyEngine e = new MyEngine(seeded(6));
		e.prepare();
		for (int i = 0; i < 30; i++) e.step();
		FacilitySnapshot first = e.snapshot();
		assertFalse(first.moves().isEmpty());
		assertEquals(9, first.stations().length);
		assertEquals(4, first.storages().length);
		assertTrue(e.snapshot().moves().isEmpty());
	}

	@Test
	void manualBreakdownStopsNewWorkAndRepairRestartsIt() {
		Trace.setTraceLevel(Trace.Level.ERR);
		MyEngine e = new MyEngine(seeded(8));
		e.prepare();
		e.toggleBreakdown(SimulationConfig.SORTING);
		for (int i = 0; i < 60; i++) e.step();
		StationView sorting = e.snapshot().stations()[SimulationConfig.SORTING];
		assertEquals(StationState.DOWN, sorting.state());
		assertTrue(sorting.queueLength() > 0);
		e.toggleBreakdown(SimulationConfig.SORTING);
		assertNotEquals(StationState.DOWN, e.snapshot().stations()[SimulationConfig.SORTING].state());
	}

	@Test
	void storageLevelNeverGoesNegative() {
		Storage st = new Storage("test", 5000);
		Customer a = new Customer(1, WasteType.PLASTIC, 333.3), b = new Customer(2, WasteType.PLASTIC, 777.7);
		st.put(a, 1);
		st.put(b, 2);
		st.take(3);
		st.take(4);
		assertEquals(0, st.getLevel(), 0);
		assertTrue(st.getLevel() >= 0);
	}

	@Test
	void invalidConfigIsRejected() {
		SimulationConfig c = new SimulationConfig();
		c.getStation(SimulationConfig.SORTING).setServers(0);
		assertThrows(IllegalArgumentException.class, c::validate);
		assertThrows(IllegalArgumentException.class, () -> new MyEngine(c));
		SimulationConfig d = new SimulationConfig();
		d.setDuration(-5);
		assertThrows(IllegalArgumentException.class, d::validate);
		SimulationConfig e = new SimulationConfig();
		e.getStorageCapacity()[0] = 100;         // smaller than the largest batch
		assertThrows(IllegalArgumentException.class, e::validate);
	}
}
