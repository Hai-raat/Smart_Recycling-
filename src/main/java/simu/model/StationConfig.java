package simu.model;

/** Settings of one service point: name, number of parallel servers and processing-time distribution. */
public class StationConfig {
	private final String name;
	private int servers;
	private DistributionSpec time;

	public StationConfig(String name, int servers, DistributionSpec time) {
		this.name = name; this.servers = servers; this.time = time;
	}

	public String getName() { return name; }
	public int getServers() { return servers; }
	public void setServers(int servers) { this.servers = servers; }
	public DistributionSpec getTime() { return time; }
	public void setTime(DistributionSpec time) { this.time = time; }

	public StationConfig copy() { return new StationConfig(name, servers, time.copy()); }
}
