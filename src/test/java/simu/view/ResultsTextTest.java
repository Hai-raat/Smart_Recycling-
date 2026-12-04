package simu.view;

import org.junit.jupiter.api.Test;
import simu.model.SimulationResults;

import static org.junit.jupiter.api.Assertions.*;

/** The results page must show every printout of the definition document, including remaining waste and throughput. */
class ResultsTextTest {
	private static SimulationResults sample() {
		SimulationResults r = new SimulationResults();
		r.batchesReceived = 95;
		r.batchesDispatched = 52;
		r.remainingKg = 23_300;
		r.throughputKgPerMin = 87.54;
		return r;
	}

	@Test
	void receivedCardShowsWasteStillInside() {
		assertEquals("95 batches, 23.3 t still inside", ResultsText.receivedNote(sample()));
	}

	@Test
	void recoveredCardShowsThroughput() {
		assertEquals("52 batches, 87.5 kg/min", ResultsText.recoveredNote(sample()));
	}
}
