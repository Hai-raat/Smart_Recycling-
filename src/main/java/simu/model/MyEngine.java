package simu.model;

import eduni.distributions.ContinuousGenerator;
import eduni.distributions.Negexp;
import simu.framework.*;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Simulator of the recycling facility, built on the three-phase framework.
 *
 * <pre>
 *  ARRIVAL -> Reception -> Weighing -> Sorting -+-> Plastic -> [Storage] -+
 *                                               +-> Paper   -> [Storage] -+-> Dispatch -> exit
 *                                               +-> Glass   -> [Storage] -+
 *                                               +-> Metal   -> [Storage] -+
 *                                               +-> Reject -> exit   (contaminated waste)
 * </pre>
 *
 * Every storage area has a finite capacity. If it is full, a finished batch stays blocked in its
 * processing station. Sorting and the processing lines can break down at random or by the user.
 *
 * <p>The engine can be run in one go with {@link #run()} or one event time at a time with
 * {@link #step()}, which is what the animation uses (pause, step, speed).</p>
 * The framework class {@link Engine} is not modified; its run loop is replaced here.
 */
public class MyEngine extends Engine {
	private static final EventType[] DEP = {
		EventType.DEP_RECEPTION, EventType.DEP_WEIGHING, EventType.DEP_SORTING,
		EventType.DEP_PLASTIC, EventType.DEP_PAPER, EventType.DEP_GLASS, EventType.DEP_METAL,
		EventType.DEP_REJECT, EventType.DEP_DISPATCH
	};
	private static final int MAX_PENDING_MOVES = 400;
	private static final int MAX_QUEUE_PIPS = 10;

	private final SimulationConfig config;
	private final double duration;
	private final Clock clock = Clock.getInstance();
	private final ArrivalProcess arrivalProcess;
	private final ServicePoint[] servicePoints = new ServicePoint[DEP.length];
	private final Map<EventType, ServicePoint> byEvent = new EnumMap<>(EventType.class);
	private final Storage[] storages = new Storage[4];
	private final Random typeRandom, quantityRandom;
	private final ContinuousGenerator breakdownGen, repairGen;
	private final List<Move> pendingMoves = new ArrayList<>();

	private int nextId = 1, received = 0, dispatchedCount = 0, rejectedCount = 0;
	private double receivedKg, sortedKg, processedKg, dispatchedKg, rejectedKg, timeInSystemSum;
	private boolean prepared = false, finished = false;
	private final List<double[]> timeSeries = new ArrayList<>();
	private double nextSample = 0;
	private final double sampleInterval;
	private SimulationResults results;

	public MyEngine(SimulationConfig cfg) {
		this.config = cfg.copy();
		config.validate();
		this.duration = config.getDuration();
		clock.setClock(0);                       // Clock is a singleton: reset it for every run

		Random seeder = config.getSeed() == 0 ? new Random() : new Random(config.getSeed());
		for (int i = 0; i < servicePoints.length; i++) {
			StationConfig sc = config.getStation(i);
			servicePoints[i] = new ServicePoint(sc.getName(), sc.getServers(),
					sc.getTime().createGenerator(nextSeed(seeder)), eventList, DEP[i]);
			byEvent.put(DEP[i], servicePoints[i]);
		}
		for (int m = 0; m < storages.length; m++)
			storages[m] = new Storage(WasteType.values()[m].getLabel() + " storage", config.getStorageCapacity()[m]);

		typeRandom = new Random(nextSeed(seeder));
		quantityRandom = new Random(nextSeed(seeder));
		arrivalProcess = new ArrivalProcess(config.getArrival().createGenerator(nextSeed(seeder)), eventList, EventType.ARRIVAL);
		breakdownGen = new Negexp(Math.max(1, config.getBreakdownMtbf()), nextSeed(seeder));
		repairGen = new Negexp(Math.max(1, config.getRepairMean()), nextSeed(seeder));
		setSimulationTime(duration);
		sampleInterval = Math.max(1, duration / 150);
	}

	private static long nextSeed(Random r) { return Integer.toUnsignedLong(r.nextInt()); }

	// ------------------------------------------------------------------ running

	/** Schedule the first arrival (and the first breakdowns). Called once before stepping. */
	public void prepare() {
		if (prepared) return;
		initialize();
		prepared = true;
	}

	@Override
	protected void initialize() {
		arrivalProcess.generateNextEvent();
		if (config.getBreakdownMtbf() > 0) {
			for (int i = SimulationConfig.SORTING; i <= SimulationConfig.METAL; i++)
				eventList.add(new Event(new StationFailureEvent(i, true), breakdownGen.sample()));
		}
	}

	/**
	 * Run the A, B and C phases for the next event time.
	 *
	 * @return true if the simulation can continue, false when the duration has been reached
	 */
	public boolean step() {
		prepare();
		if (finished) return false;
		double next = nextEventTime();
		if (next > duration) {                                      // also true for an empty event list
			clock.setClock(duration);
			finished = true;
			return false;
		}
		clock.setClock(next);                                       // A phase
		while (nextEventTime() == clock.getClock())                 // B phase
			runEvent(eventList.remove());
		tryCEvents();                                               // C phase
		sampleTimeSeries();
		return true;
	}

	/**
	 * Time of the next event, or positive infinity if the event list is empty.
	 * The supplied {@link EventList} throws a NullPointerException when it is empty and has no
	 * isEmpty() method; the framework is kept unchanged, so the empty case is caught here.
	 */
	private double nextEventTime() {
		try {
			return eventList.getNextEventTime();
		} catch (NullPointerException empty) {
			return Double.POSITIVE_INFINITY;
		}
	}

	/** Run the whole simulation without pausing and compute the results. */
	@Override
	public void run() {
		prepare();
		while (step()) { /* keep stepping */ }
		finish();
	}

	/** Compute the results; call after {@link #step()} has returned false. */
	public void finish() { results(); }

	public double getTime() { return clock.getClock(); }
	public boolean isFinished() { return finished; }

	private void sampleTimeSeries() {
		while (clock.getClock() >= nextSample) {
			int waiting = 0;
			for (ServicePoint p : servicePoints) waiting += p.getQueueLength();
			timeSeries.add(new double[] {nextSample, waiting, received - dispatchedCount - rejectedCount});
			nextSample += sampleInterval;
		}
	}

	// ------------------------------------------------------------------ B phase

	private WasteType drawType() {
		double[] mix = config.getMix();
		double sum = 0;
		for (double p : mix) sum += p;
		double x = typeRandom.nextDouble() * sum;
		WasteType[] types = WasteType.values();
		for (int i = 0; i < types.length; i++) {
			x -= mix[i];
			if (x < 0) return types[i];
		}
		return types[types.length - 1];
	}

	private void move(Customer c, FacilityNode from, FacilityNode to) {
		if (pendingMoves.size() < MAX_PENDING_MOVES)
			pendingMoves.add(new Move(c.getId(), c.getType(), c.getQuantity(), from, to));
	}

	@Override
	protected void runEvent(Event t) {
		double now = clock.getClock();
		if (t.getType() instanceof StationFailureEvent f) {
			handleFailure(f);
			return;
		}
		EventType type = (EventType) t.getType();
		if (type == EventType.ARRIVAL) {
			double q = config.getMinQuantity() + quantityRandom.nextDouble() * (config.getMaxQuantity() - config.getMinQuantity());
			Customer c = new Customer(nextId++, drawType(), q);
			received++;
			receivedKg += q;
			servicePoints[SimulationConfig.RECEPTION].addQueue(c);
			move(c, FacilityNode.ARRIVAL, FacilityNode.RECEPTION);
			arrivalProcess.generateNextEvent();
			return;
		}

		ServicePoint sp = byEvent.get(type);
		Customer c = sp.completeService();
		switch (type) {
		case DEP_RECEPTION:
			servicePoints[SimulationConfig.WEIGHING].addQueue(c);
			move(c, FacilityNode.RECEPTION, FacilityNode.WEIGHING);
			break;
		case DEP_WEIGHING:
			servicePoints[SimulationConfig.SORTING].addQueue(c);
			move(c, FacilityNode.WEIGHING, FacilityNode.SORTING);
			break;
		case DEP_SORTING:
			if (c.getType().isRecyclable()) {
				sortedKg += c.getQuantity();
				int line = SimulationConfig.PLASTIC + c.getType().ordinal();
				servicePoints[line].addQueue(c);
				move(c, FacilityNode.SORTING, FacilityNode.ofStation(line));
			} else {
				servicePoints[SimulationConfig.REJECT].addQueue(c);
				move(c, FacilityNode.SORTING, FacilityNode.REJECT);
			}
			break;
		case DEP_PLASTIC: case DEP_PAPER: case DEP_GLASS: case DEP_METAL:
			processedKg += c.getQuantity();
			int m = c.getType().ordinal();
			if (storages[m].hasSpaceFor(c)) {
				storages[m].put(c, now);
				move(c, FacilityNode.ofStation(SimulationConfig.PLASTIC + m), FacilityNode.ofStorage(m));
			} else {
				sp.block(c);                         // wait in the station until storage has room
			}
			break;
		case DEP_REJECT:
			c.setRejected(true);
			rejectedCount++;
			rejectedKg += c.getQuantity();
			move(c, FacilityNode.REJECT, FacilityNode.EXIT);
			finish(c, now);
			break;
		case DEP_DISPATCH:
			dispatchedCount++;
			dispatchedKg += c.getQuantity();
			move(c, FacilityNode.DISPATCH, FacilityNode.EXIT);
			finish(c, now);
			break;
		default: break;
		}
	}

	private void handleFailure(StationFailureEvent f) {
		double now = clock.getClock();
		ServicePoint sp = servicePoints[f.getStation()];
		sp.setRandomDown(f.isBreakdown());
		if (f.isBreakdown())
			eventList.add(new Event(new StationFailureEvent(f.getStation(), false), now + DistributionSpec.sample(repairGen)));
		else
			eventList.add(new Event(new StationFailureEvent(f.getStation(), true), now + DistributionSpec.sample(breakdownGen)));
	}

	private void finish(Customer c, double now) {
		c.setRemovalTime(now);
		timeInSystemSum += c.getTimeInSystem();
		c.reportResults();
	}

	// ------------------------------------------------------------------ C phase

	@Override
	protected void tryCEvents() {
		double now = clock.getClock();
		ServicePoint dispatch = servicePoints[SimulationConfig.DISPATCH];
		boolean progress = true;
		while (progress) {
			progress = false;
			// finished batches waiting in a processing station move into storage when there is room
			for (int m = 0; m < storages.length; m++) {
				ServicePoint line = servicePoints[SimulationConfig.PLASTIC + m];
				while (line.hasBlocked() && storages[m].hasSpaceFor(line.peekBlocked())) {
					Customer c = line.releaseBlocked();
					storages[m].put(c, now);
					move(c, FacilityNode.ofStation(SimulationConfig.PLASTIC + m), FacilityNode.ofStorage(m));
					progress = true;
				}
			}
			// a free truck takes the batch that has waited longest in any storage
			while (dispatch.getBusyServers() + dispatch.getQueueLength() < dispatch.getServers()) {
				int best = -1;
				for (int m = 0; m < storages.length; m++) {
					Customer head = storages[m].peek();
					if (head != null && (best < 0 || head.getStoredAt() < storages[best].peek().getStoredAt())) best = m;
				}
				if (best < 0) break;
				Customer c = storages[best].take(now);
				dispatch.addQueue(c);
				move(c, FacilityNode.ofStorage(best), FacilityNode.DISPATCH);
				progress = true;
			}
			for (ServicePoint p : servicePoints) {
				while (p.canBegin()) { p.beginService(); progress = true; }
			}
		}
	}

	// ------------------------------------------------------------------ user influence while running

	/** Break the machine of a station down, or repair it (manual what-if). Only sorting and the processing lines. */
	public void toggleBreakdown(int station) {
		if (station < SimulationConfig.SORTING || station > SimulationConfig.METAL) return;
		ServicePoint sp = servicePoints[station];
		sp.setManualDown(!sp.isManualDown());
		if (!sp.isDown()) tryCEvents();    // repaired: start waiting work at once
	}

	// ------------------------------------------------------------------ outputs

	/** Picture of the facility now. Also hands over (and clears) the moves since the last snapshot. */
	public FacilitySnapshot snapshot() {
		StationView[] st = new StationView[servicePoints.length];
		int inFacility = 0;
		for (int i = 0; i < st.length; i++) {
			ServicePoint p = servicePoints[i];
			st[i] = new StationView(p.getName(), p.getState(), p.getServers(), p.getBusyServers(),
					p.getQueueLength(), p.queuedTypes(MAX_QUEUE_PIPS));
		}
		StorageView[] sv = new StorageView[storages.length];
		for (int m = 0; m < sv.length; m++)
			sv[m] = new StorageView(storages[m].getName(), storages[m].getLevel(), storages[m].getCapacity());
		inFacility = received - dispatchedCount - rejectedCount;
		List<Move> moves = new ArrayList<>(pendingMoves);
		pendingMoves.clear();
		return new FacilitySnapshot(clock.getClock(), duration, st, sv, receivedKg, sortedKg, dispatchedKg,
				rejectedKg, inFacility, moves, finished);
	}

	@Override
	protected void results() {
		double end = clock.getClock();
		for (ServicePoint p : servicePoints) p.finalizeStats(end);
		for (Storage s : storages) s.finalizeStats(end);

		SimulationResults r = new SimulationResults();
		r.endTime = end;
		r.batchesReceived = received;
		r.batchesDispatched = dispatchedCount;
		r.batchesRejected = rejectedCount;
		r.batchesRemaining = received - dispatchedCount - rejectedCount;
		r.receivedKg = receivedKg;
		r.processedKg = processedKg;
		r.dispatchedKg = dispatchedKg;
		r.rejectedKg = rejectedKg;
		r.remainingKg = receivedKg - dispatchedKg - rejectedKg;
		int done = dispatchedCount + rejectedCount;
		r.meanTimeInSystem = done == 0 ? 0 : timeInSystemSum / done;
		r.throughputKgPerMin = end == 0 ? 0 : dispatchedKg / end;
		r.recoveryRate = receivedKg == 0 ? 0 : dispatchedKg / receivedKg;
		for (ServicePoint p : servicePoints) r.stations.add(new StationResult(p, end));
		for (Storage s : storages) r.storages.add(new StorageResult(s, end));
		r.timeSeries.addAll(timeSeries);
		this.results = r;
	}

	/** Results of the finished run; null until {@link #finish()} has been called. */
	public SimulationResults getResults() { return results; }
	public SimulationConfig getConfig() { return config; }
}
