package simu.model;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import simu.framework.Trace;

import static org.junit.jupiter.api.Assertions.*;


class StorageTest {
	@BeforeAll
	static void quiet() { Trace.setTraceLevel(Trace.Level.WAR); }

	private Customer batch(int id, double kg) { return new Customer(id, WasteType.PLASTIC, kg); }

	@Test
	void newStorageIsEmpty() {
		Storage s = new Storage("Plastic", 1000);
		assertTrue(s.isEmpty());
		assertFalse(s.isFull());
		assertEquals(1000, s.getFreeSpace(), 1e-9);
		assertEquals(0, s.getFillPercent(), 1e-9);
	}

	@Test
	void puttingABatchUsesSpace() {
		Storage s = new Storage("Plastic", 1000);
		s.put(batch(1, 400), 0);
		assertEquals(400, s.getLevel(), 1e-9);
		assertEquals(600, s.getFreeSpace(), 1e-9);
		assertEquals(40, s.getFillPercent(), 1e-9);
		assertEquals(1, s.getBatchCount());
	}

	@Test
	void batchThatDoesNotFitIsRefused() {
		Storage s = new Storage("Plastic", 1000);
		s.put(batch(1, 800), 0);
		assertFalse(s.hasSpaceFor(batch(2, 300)), "800 + 300 kg is more than 1000 kg");
		assertTrue(s.hasSpaceFor(batch(3, 200)), "800 + 200 kg fits exactly");
	}

	@Test
	void storageIsFullAtCapacity() {
		Storage s = new Storage("Plastic", 1000);
		s.put(batch(1, 1000), 0);
		assertTrue(s.isFull());
		assertEquals(0, s.getFreeSpace(), 1e-9);
		assertEquals(100, s.getFillPercent(), 1e-9);
	}

	@Test
	void oldestBatchLeavesFirstAndFreesSpace() {
		Storage s = new Storage("Plastic", 1000);
		Customer first = batch(1, 300);
		Customer second = batch(2, 500);
		s.put(first, 0);
		s.put(second, 1);
		assertSame(first, s.take(2), "first in, first out");
		assertEquals(500, s.getFreeSpace(), 1e-9);
		assertSame(second, s.take(3));
		assertTrue(s.isEmpty());
		assertNull(s.take(4), "taking from an empty storage gives null");
	}

	@Test
	void toStringShowsTheLevel() {
		Storage s = new Storage("Plastic", 1000);
		s.put(batch(1, 400), 0);
		assertEquals("Plastic storage: 400 / 1000 kg (40 %), 1 batches", s.toString());
		assertEquals("Batch #7: Plastic, 250 kg", batch(7, 250).toString());
	}
}
