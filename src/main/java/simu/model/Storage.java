package simu.model;

import java.util.LinkedList;

/** Storage area for one material with a finite capacity in kg. First in, first out. */
public class Storage {
	private final String name;
	private final double capacity;
	private final LinkedList<Customer> items = new LinkedList<>();
	private double level = 0;
	private double maxLevel = 0;
	private double levelIntegral = 0;
	private double lastChange = 0;
	private double fullTime = 0;          // time during which the storage could not take an average batch

	public Storage(String name, double capacity) { this.name = name; this.capacity = capacity; }

	public boolean hasSpaceFor(Customer c) { return level + c.getQuantity() <= capacity; }

	public void put(Customer c, double now) {
		advance(now);
		c.setStoredAt(now);
		items.add(c);
		level += c.getQuantity();
		maxLevel = Math.max(maxLevel, level);
	}

	public Customer take(double now) {
		advance(now);
		Customer c = items.poll();
		if (c != null) level = items.isEmpty() ? 0 : Math.max(0, level - c.getQuantity());   // avoid tiny negative rounding errors
		return c;
	}

	/** Oldest batch in storage, or null. */
	public Customer peek() { return items.peek(); }
	public boolean isEmpty() { return items.isEmpty(); }

	private void advance(double now) {
		levelIntegral += level * (now - lastChange);
		if (level >= 0.95 * capacity) fullTime += now - lastChange;
		lastChange = now;
	}

	/** Update time-based statistics up to {@code now}. */
	public void finalizeStats(double now) { advance(now); }

	public String getName() { return name; }
	public double getLevel() { return level; }
	public double getCapacity() { return capacity; }
	public double getMaxLevel() { return maxLevel; }
	public int getBatchCount() { return items.size(); }
	public double getMeanLevel(double total) { return total == 0 ? 0 : levelIntegral / total; }
	/** Share of the run during which the storage was at least 95 % full. */
	public double getFullShare(double total) { return total == 0 ? 0 : fullTime / total; }
}
