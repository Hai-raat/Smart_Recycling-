package simu.model;

/** Read-only picture of one storage area at one moment. */
public record StorageView(String name, double level, double capacity) {
	public double fillRatio() { return capacity == 0 ? 0 : level / capacity; }
}
