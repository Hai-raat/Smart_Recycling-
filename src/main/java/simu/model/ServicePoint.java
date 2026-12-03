package simu.model;

import eduni.distributions.ContinuousGenerator;
import simu.framework.*;

import java.util.*;

/**
 * Service point: a FIFO queue and one or more parallel servers.
 *
 * <p>The framework's {@link Event} carries no customer, so the service point remembers who is
 * being served: a completion event always belongs to the batch with the earliest planned end time.
 * If the next place is full, a finished batch stays in its server ("blocked").
 * A broken machine does not start new work, but finishes what it has already started.</p>
 */
public class ServicePoint {
	private static class Slot {
		final Customer customer; final double end;
		Slot(Customer c, double end) { this.customer = c; this.end = end; }
	}

	private final String name;
	private final int servers;
	private final ContinuousGenerator generator;
	private final EventList eventList;
	private final EventType eventTypeScheduled;

	private final LinkedList<Customer> queue = new LinkedList<>();
	private final LinkedList<Double> enqueueTimes = new LinkedList<>();
	private final PriorityQueue<Slot> inService = new PriorityQueue<>(Comparator.comparingDouble(s -> s.end));
	private final LinkedList<Customer> blocked = new LinkedList<>();

	private boolean manualDown = false, randomDown = false;

	// measurements (time-weighted values are integrated in advance())
	private double lastUpdate = 0;
	private double busyIntegral = 0, queueIntegral = 0, blockedIntegral = 0, downTime = 0;
	private int started = 0, served = 0, maxQueue = 0;
	private double totalWait = 0, maxWait = 0, servedQuantity = 0;

	public ServicePoint(String name, int servers, ContinuousGenerator generator, EventList eventList, EventType type) {
		this.name = name; this.servers = servers; this.generator = generator;
		this.eventList = eventList; this.eventTypeScheduled = type;
	}

	/** Bring the time-weighted statistics up to {@code now}; called before every state change. */
	private void advance(double now) {
		double dt = now - lastUpdate;
		if (dt > 0) {
			busyIntegral += inService.size() * dt;
			queueIntegral += queue.size() * dt;
			blockedIntegral += blocked.size() * dt;
			if (isDown()) downTime += dt;
		}
		lastUpdate = now;
	}

	private static double now() { return Clock.getInstance().getClock(); }

	public void addQueue(Customer c) {
		advance(now());
		queue.add(c);
		enqueueTimes.add(now());
		maxQueue = Math.max(maxQueue, queue.size());
	}

	/** True if there is work waiting and a free, working server. */
	public boolean canBegin() {
		return !queue.isEmpty() && !isDown() && inService.size() + blocked.size() < servers;
	}

	public void beginService() {
		double t = now();
		advance(t);
		Customer c = queue.poll();
		double wait = t - enqueueTimes.poll();
		totalWait += wait;
		maxWait = Math.max(maxWait, wait);
		started++;
		double serviceTime = DistributionSpec.sample(generator);
		inService.add(new Slot(c, t + serviceTime));
		Trace.out(Trace.Level.INFO, "[" + name + "] start batch #" + c.getId() + ", service time " + String.format("%.2f", serviceTime));
		eventList.add(new Event(eventTypeScheduled, t + serviceTime));
	}

	/** A service-end event occurred: the batch with the earliest end time is finished. */
	public Customer completeService() {
		advance(now());
		Slot s = inService.poll();
		served++;
		servedQuantity += s.customer.getQuantity();
		return s.customer;
	}

	/** The finished batch cannot move on yet; it keeps occupying its server. */
	public void block(Customer c) { advance(now()); blocked.add(c); }
	public boolean hasBlocked() { return !blocked.isEmpty(); }
	public Customer peekBlocked() { return blocked.peek(); }
	public Customer releaseBlocked() { advance(now()); return blocked.poll(); }

	// ---- breakdowns
	public boolean isDown() { return manualDown || randomDown; }
	public void setManualDown(boolean down) { advance(now()); manualDown = down; }
	public boolean isManualDown() { return manualDown; }
	public void setRandomDown(boolean down) { advance(now()); randomDown = down; }

	/** Update statistics at the end of the run. */
	public void finalizeStats(double end) { advance(end); }

	// ---- information for the animation
	public StationState getState() {
		if (isDown()) return StationState.DOWN;
		if (!blocked.isEmpty()) return StationState.BLOCKED;
		if (!inService.isEmpty()) return StationState.PROCESSING;
		return StationState.IDLE;
	}

	/** Waste type ordinals of the first {@code max} waiting batches. */
	public int[] queuedTypes(int max) {
		int n = Math.min(max, queue.size());
		int[] r = new int[n];
		int i = 0;
		for (Customer c : queue) { if (i >= n) break; r[i++] = c.getType().ordinal(); }
		return r;
	}

	public String getName() { return name; }
	public int getServers() { return servers; }
	public int getServed() { return served; }
	public double getServedQuantity() { return servedQuantity; }
	public int getQueueLength() { return queue.size(); }
	public int getBusyServers() { return inService.size() + blocked.size(); }
	public int getBlockedCount() { return blocked.size(); }
	public int getMaxQueue() { return maxQueue; }
	public int getRemaining() { return queue.size() + inService.size() + blocked.size(); }
	public double getMeanWait() { return started == 0 ? 0 : totalWait / started; }
	public double getMaxWait() { return maxWait; }
	public double getUtilization(double total) { return total == 0 ? 0 : busyIntegral / (servers * total); }
	public double getBlockedShare(double total) { return total == 0 ? 0 : blockedIntegral / (servers * total); }
	public double getMeanQueueLength(double total) { return total == 0 ? 0 : queueIntegral / total; }
	public double getDownShare(double total) { return total == 0 ? 0 : downTime / total; }
}
