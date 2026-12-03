package simu.model;

/** Read-only picture of one service point at one moment. */
public record StationView(String name, StationState state, int servers, int busy,
		int queueLength, int[] queuedTypes) { }
