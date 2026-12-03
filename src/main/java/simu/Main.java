package simu;

import simu.view.SimulatorGUI;

/** Separate launcher class: JavaFX applications must be started from a class that does not extend Application. */
public class Main {
	public static void main(String[] args) {
		SimulatorGUI.launch(SimulatorGUI.class, args);
	}
}
