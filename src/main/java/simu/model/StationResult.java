package simu.model;

/** Measured values of one service point after a run. */
public class StationResult {
	private final String name;
	private final int servers, served, maxQueue, remaining;
	private final double utilization, meanWait, maxWait, meanQueueLength, blockedShare, downShare;

	public StationResult(ServicePoint p, double endTime) {
		name = p.getName();
		servers = p.getServers();
		served = p.getServed();
		maxQueue = p.getMaxQueue();
		remaining = p.getRemaining();
		utilization = p.getUtilization(endTime);
		meanWait = p.getMeanWait();
		maxWait = p.getMaxWait();
		meanQueueLength = p.getMeanQueueLength(endTime);
		blockedShare = p.getBlockedShare(endTime);
		downShare = p.getDownShare(endTime);
	}

	public String getName() { return name; }
	public int getServers() { return servers; }
	public int getServed() { return served; }
	public int getMaxQueue() { return maxQueue; }
	public int getRemaining() { return remaining; }
	public double getUtilization() { return utilization; }
	public double getMeanWait() { return meanWait; }
	public double getMaxWait() { return maxWait; }
	public double getMeanQueueLength() { return meanQueueLength; }
	/** Share of server time lost because the finished batch could not move on (storage full). */
	public double getBlockedShare() { return blockedShare; }
	/** Share of the run during which the machine was broken. */
	public double getDownShare() { return downShare; }
}
