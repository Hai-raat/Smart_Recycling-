package simu.model;

import simu.framework.IEventType;

/** Event type for a random machine breakdown or repair; carries the number of the affected station. */
public class StationFailureEvent implements IEventType {
	private final int station;
	private final boolean breakdown;

	public StationFailureEvent(int station, boolean breakdown) {
		this.station = station;
		this.breakdown = breakdown;
	}

	public int getStation() { return station; }
	/** true = machine breaks down, false = machine is repaired. */
	public boolean isBreakdown() { return breakdown; }

	@Override
	public String toString() { return (breakdown ? "BREAKDOWN_" : "REPAIR_") + station; }
}
