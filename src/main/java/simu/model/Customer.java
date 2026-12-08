package simu.model;

import simu.framework.Clock;
import simu.framework.Trace;

import java.util.Locale;

/** A batch of waste (the "customer" of the framework): material type, quantity in kg and timing data. */
public class Customer {
	private final int id;
	private final WasteType type;
	private final double quantity;
	private final double arrivalTime;
	private double storedAt;
	private double removalTime;
	private boolean rejected;

	public Customer(int id, WasteType type, double quantity) {
		this.id = id;
		this.type = type;
		this.quantity = quantity;
		this.arrivalTime = Clock.getInstance().getClock();
		Trace.out(Trace.Level.INFO, String.format("New batch #%d (%s, %.0f kg) arrived at %.2f",
				id, type.getLabel(), quantity, arrivalTime));
	}

	public int getId() { return id; }
	public WasteType getType() { return type; }
	public double getQuantity() { return quantity; }
	public double getArrivalTime() { return arrivalTime; }
	public double getStoredAt() { return storedAt; }
	public void setStoredAt(double t) { storedAt = t; }
	public double getRemovalTime() { return removalTime; }
	public void setRemovalTime(double t) { removalTime = t; }
	public boolean isRejected() { return rejected; }
	public void setRejected(boolean r) { rejected = r; }
	public double getTimeInSystem() { return removalTime - arrivalTime; }

	/** Print the measured values of a finished batch to the trace. */
	public void reportResults() {
		Trace.out(Trace.Level.INFO, String.format("Batch #%d (%s) left at %.2f, time in system %.2f%s",
				id, type.getLabel(), removalTime, getTimeInSystem(), rejected ? " [rejected]" : ""));
	}

	/** Short readable description, for example "Batch #12: Glass, 640 kg". */
	@Override
	public String toString() {
		return String.format(Locale.US, "Batch #%d: %s, %.0f kg%s", id, type.getLabel(), quantity, rejected ? " (rejected)" : "");
	}
}
