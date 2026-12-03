package simu.model;

/** What a service point is doing right now (shown by the animation). */
public enum StationState {
	IDLE("Idle"), PROCESSING("Processing"), BLOCKED("Blocked"), DOWN("Broken");

	private final String label;
	StationState(String label) { this.label = label; }
	public String getLabel() { return label; }
}
