package simu.textui;

import simu.framework.Trace;
import simu.model.MyEngine;
import simu.model.SimulationConfig;

/** Command-line version of the simulator: same model, no GUI. Set Trace.Level.INFO for a full event trace. */
public class TextSimulator {
	public static void main(String[] args) {
		Trace.setTraceLevel(Trace.Level.WAR);
		SimulationConfig config = new SimulationConfig();
		MyEngine engine = new MyEngine(config);
		engine.run();
		System.out.println(engine.getResults().toText());
	}
}
