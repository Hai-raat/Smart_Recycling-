package simu.model;

/**
 * Places in the facility that a batch can travel between. The visualisation uses these
 * to animate movement; the model only reports them, it never draws anything.
 */
public enum FacilityNode {
	ARRIVAL, RECEPTION, WEIGHING, SORTING, PLASTIC, PAPER, GLASS, METAL, REJECT, DISPATCH,
	STORAGE_PLASTIC, STORAGE_PAPER, STORAGE_GLASS, STORAGE_METAL, EXIT;

	/** Node of service point number {@code index} (see {@link SimulationConfig#STATION_NAMES}). */
	public static FacilityNode ofStation(int index) { return values()[1 + index]; }

	/** Node of the storage area for material {@code materialOrdinal} (0 = plastic ... 3 = metal). */
	public static FacilityNode ofStorage(int materialOrdinal) { return values()[10 + materialOrdinal]; }
}
