package simu.model;

/** Measured values of one storage area after a run. */
public class StorageResult {
	private final String name;
	private final double capacity, endLevel, maxLevel, meanLevel, fullShare;

	public StorageResult(Storage s, double endTime) {
		name = s.getName();
		capacity = s.getCapacity();
		endLevel = s.getLevel();
		maxLevel = s.getMaxLevel();
		meanLevel = s.getMeanLevel(endTime);
		fullShare = s.getFullShare(endTime);
	}

	public String getName() { return name; }
	public double getCapacity() { return capacity; }
	public double getEndLevel() { return endLevel; }
	public double getMaxLevel() { return maxLevel; }
	public double getMeanLevel() { return meanLevel; }
	public double getFullShare() { return fullShare; }
	public double getMeanOccupancy() { return capacity == 0 ? 0 : meanLevel / capacity; }
}
