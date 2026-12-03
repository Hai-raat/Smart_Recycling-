package simu.controller;

import simu.model.FacilitySnapshot;
import simu.model.MyEngine;
import simu.model.SimulationResults;

/**
 * Runs a {@link MyEngine} in its own thread and lets the user influence it while it is running:
 * pause, resume, single step, change speed, break a machine down.
 *
 * <p>The engine is only touched while holding {@code lock}, so the JavaFX thread and the
 * simulation thread never use it at the same time.</p>
 */
public class SimulationRunner implements Runnable {
	/** Wall-clock milliseconds one simulated minute lasts at speed 1x. */
	public static final double MS_PER_SIM_MINUTE = 200;
	public static final double MAX_SPEED = Double.POSITIVE_INFINITY;
	private static final long MIN_PUBLISH_INTERVAL_MS = 16;

	private final MyEngine engine;
	private final ISimulatorUI ui;
	private final Object lock = new Object();
	private boolean paused = false;
	private boolean stepRequested = false;
	private volatile boolean stopped = false;
	private volatile double speed = 1.0;
	private long lastPublish = 0;
	private SimulationResults results;

	public SimulationRunner(MyEngine engine, ISimulatorUI ui) {
		this.engine = engine;
		this.ui = ui;
	}

	@Override
	public void run() {
		try {
			synchronized (lock) {
				engine.prepare();
				ui.showSnapshot(engine.snapshot());
			}
			ui.setRunState(RunState.RUNNING);
			boolean more = true;
			while (more && !stopped) {
				double simDelta = 0;
				boolean manualStep = false;
				synchronized (lock) {
					while (paused && !stepRequested && !stopped) waitOnLock();
					if (stopped) break;
					manualStep = stepRequested;
					stepRequested = false;
					double before = engine.getTime();
					more = engine.step();
					simDelta = engine.getTime() - before;
					publish(manualStep || paused || !more);
				}
				if (more && !manualStep) pace(simDelta);
			}
			if (!stopped) {
				synchronized (lock) {
					engine.finish();
					results = engine.getResults();
					ui.showSnapshot(engine.snapshot());
				}
				ui.showResults(results);
				ui.setRunState(RunState.FINISHED);
			}
		} catch (RuntimeException e) {
			ui.showError("The simulation stopped because of an error: " + e);
			ui.setRunState(RunState.IDLE);
		}
	}

	/** Send a snapshot to the view, at most about 60 times a second unless forced. */
	private void publish(boolean force) {
		long now = System.currentTimeMillis();
		if (force || now - lastPublish >= MIN_PUBLISH_INTERVAL_MS) {
			ui.showSnapshot(engine.snapshot());
			lastPublish = now;
		}
	}

	/** Wait so that the simulation proceeds at the chosen speed; reacts quickly to speed changes and pause. */
	private void pace(double simDelta) {
		double remainingSim = simDelta;
		long last = System.nanoTime();
		while (remainingSim > 0 && !stopped) {
			double s = speed;
			if (s == MAX_SPEED) return;
			synchronized (lock) {
				if (paused) return;
			}
			try {
				Thread.sleep(8);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			}
			long now = System.nanoTime();
			double elapsedMs = (now - last) / 1e6;
			last = now;
			remainingSim -= elapsedMs * s / MS_PER_SIM_MINUTE;
		}
	}

	private void waitOnLock() {
		try {
			lock.wait();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			stopped = true;
		}
	}

	// ---- influence from the user (called from the JavaFX thread)

	public void pause() {
		synchronized (lock) { paused = true; }
		ui.setRunState(RunState.PAUSED);
	}

	public void resume() {
		synchronized (lock) { paused = false; lock.notifyAll(); }
		ui.setRunState(RunState.RUNNING);
	}

	/** Advance to the next event time while paused. */
	public void step() {
		synchronized (lock) {
			if (!paused) paused = true;
			stepRequested = true;
			lock.notifyAll();
		}
		ui.setRunState(RunState.PAUSED);
	}

	/** @param factor speed factor, or {@link #MAX_SPEED} to run as fast as possible */
	public void setSpeed(double factor) { speed = factor; }
	public double getSpeed() { return speed; }

	/** Break a machine down or repair it, and show the change at once. */
	public void toggleBreakdown(int station) {
		synchronized (lock) {
			engine.toggleBreakdown(station);
			ui.showSnapshot(engine.snapshot());
			lock.notifyAll();
		}
	}

	/** End the run without producing results. */
	public void stop() {
		synchronized (lock) { stopped = true; lock.notifyAll(); }
	}

	public boolean isStopped() { return stopped; }
}
