package simu.model;

import java.util.List;

/**
 * Immutable picture of the whole facility. The model produces snapshots, the view draws them.
 * Because it is immutable it can safely be handed from the simulation thread to the JavaFX thread.
 */
public record FacilitySnapshot(double time, double duration, StationView[] stations, StorageView[] storages,
		double arrivedKg, double sortedKg, double recoveredKg, double rejectedKg, int batchesInFacility,
		List<Move> moves, boolean finished) { }
