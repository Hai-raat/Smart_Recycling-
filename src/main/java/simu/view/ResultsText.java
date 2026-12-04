package simu.view;

import simu.model.SimulationResults;

import java.util.Locale;

/**
 * Wording of the result cards. Kept apart from {@link ResultsPanel} (a JavaFX control) so it can be
 * unit tested without starting JavaFX.
 */
final class ResultsText {
	private ResultsText() { }

	/** Small text under the Received card: batch count and the waste still inside at the end. */
	static String receivedNote(SimulationResults r) {
		return String.format(Locale.US, "%d batches, %.1f t still inside", r.batchesReceived, r.remainingKg / 1000);
	}

	/** Small text under the Recovered card: batch count and the throughput. */
	static String recoveredNote(SimulationResults r) {
		return String.format(Locale.US, "%d batches, %.1f kg/min", r.batchesDispatched, r.throughputKgPerMin);
	}
}
