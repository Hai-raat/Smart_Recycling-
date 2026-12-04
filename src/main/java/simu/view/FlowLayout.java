package simu.view;

import simu.model.FacilityNode;

/**
 * Where everything sits in the facility diagram, for a canvas of a given size.
 * Plain geometry with no JavaFX types, so it can be unit tested.
 *
 * <p>Positions are fractions of the width and height, so the diagram scales with the window.
 * Routes between nodes are made of horizontal and vertical segments only.</p>
 */
public class FlowLayout {
	/** Every pipe in the facility: {from, to}. */
	public static final FacilityNode[][] PIPES = {
		{FacilityNode.ARRIVAL, FacilityNode.RECEPTION}, {FacilityNode.RECEPTION, FacilityNode.WEIGHING},
		{FacilityNode.WEIGHING, FacilityNode.SORTING},
		{FacilityNode.SORTING, FacilityNode.PLASTIC}, {FacilityNode.SORTING, FacilityNode.PAPER},
		{FacilityNode.SORTING, FacilityNode.GLASS}, {FacilityNode.SORTING, FacilityNode.METAL},
		{FacilityNode.SORTING, FacilityNode.REJECT},
		{FacilityNode.PLASTIC, FacilityNode.STORAGE_PLASTIC}, {FacilityNode.PAPER, FacilityNode.STORAGE_PAPER},
		{FacilityNode.GLASS, FacilityNode.STORAGE_GLASS}, {FacilityNode.METAL, FacilityNode.STORAGE_METAL},
		{FacilityNode.STORAGE_PLASTIC, FacilityNode.DISPATCH}, {FacilityNode.STORAGE_PAPER, FacilityNode.DISPATCH},
		{FacilityNode.STORAGE_GLASS, FacilityNode.DISPATCH}, {FacilityNode.STORAGE_METAL, FacilityNode.DISPATCH},
		{FacilityNode.DISPATCH, FacilityNode.EXIT}, {FacilityNode.REJECT, FacilityNode.EXIT}
	};

	private static final double MAIN_Y = 0.45;
	private static final double LINE_X = 0.56, STORAGE_X = 0.72;
	private static final double AFTER_SORTING_X = 0.45, BEFORE_DISPATCH_X = 0.80;

	private final double width, height;

	public FlowLayout(double width, double height) {
		this.width = width;
		this.height = height;
	}

	public double getWidth() { return width; }
	public double getHeight() { return height; }

	/** Fractional position {x, y} of a node. */
	private static double[] fraction(FacilityNode n) {
		switch (n) {
		case ARRIVAL: return new double[] {-0.02, MAIN_Y};
		case RECEPTION: return new double[] {0.10, MAIN_Y};
		case WEIGHING: return new double[] {0.22, MAIN_Y};
		case SORTING: return new double[] {0.34, MAIN_Y};
		case PLASTIC: return new double[] {LINE_X, 0.10};
		case PAPER: return new double[] {LINE_X, 0.30};
		case GLASS: return new double[] {LINE_X, 0.50};
		case METAL: return new double[] {LINE_X, 0.70};
		case REJECT: return new double[] {LINE_X, 0.90};
		case STORAGE_PLASTIC: return new double[] {STORAGE_X, 0.10};
		case STORAGE_PAPER: return new double[] {STORAGE_X, 0.30};
		case STORAGE_GLASS: return new double[] {STORAGE_X, 0.50};
		case STORAGE_METAL: return new double[] {STORAGE_X, 0.70};
		case DISPATCH: return new double[] {0.88, MAIN_Y};
		default: return new double[] {1.02, MAIN_Y};     // EXIT
		}
	}

	/** Centre of a node in pixels: {x, y}. */
	public double[] center(FacilityNode n) {
		double[] f = fraction(n);
		return new double[] {f[0] * width, f[1] * height};
	}

	/** Radius of a station circle in pixels, between 14 and 30. */
	public double radius() {
		return Math.max(14, Math.min(30, Math.min(width, height) * 0.045));
	}

	/** Size {width, height} of a storage tank in pixels. */
	public double[] tankSize() {
		return new double[] {radius() * 0.8, radius() * 1.6};
	}

	/**
	 * The route a batch takes from one node to the next, as points from centre to centre.
	 * A route that changes height bends at a junction, so every segment is horizontal or vertical.
	 * A route to the exit leaves the picture at the height of the node it comes from.
	 */
	public double[][] path(FacilityNode from, FacilityNode to) {
		double[] a = center(from), b = center(to);
		if (to == FacilityNode.EXIT) b = new double[] {b[0], a[1]};
		if (Math.abs(a[1] - b[1]) < 1e-9) return new double[][] {a, b};
		double jx = (from == FacilityNode.SORTING ? AFTER_SORTING_X : BEFORE_DISPATCH_X) * width;
		return new double[][] {a, {jx, a[1]}, {jx, b[1]}, b};
	}

	/** Point at {@code fraction} (clamped to 0..1) of the length of a path. */
	public static double[] pointAt(double[][] path, double fraction) {
		double f = Math.max(0, Math.min(1, fraction));
		double total = 0;
		for (int i = 1; i < path.length; i++) total += segment(path, i);
		double target = total * f;
		for (int i = 1; i < path.length; i++) {
			double seg = segment(path, i);
			if (target <= seg || i == path.length - 1) {
				double t = seg == 0 ? 1 : Math.min(1, target / seg);
				return new double[] {path[i - 1][0] + (path[i][0] - path[i - 1][0]) * t,
						path[i - 1][1] + (path[i][1] - path[i - 1][1]) * t};
			}
			target -= seg;
		}
		return path[path.length - 1].clone();
	}

	private static double segment(double[][] p, int i) {
		return Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]);
	}

	/** True for the nodes drawn as storage tanks. */
	public static boolean isStorage(FacilityNode n) {
		return n.ordinal() >= FacilityNode.STORAGE_PLASTIC.ordinal() && n != FacilityNode.EXIT;
	}

	/** The station or storage drawn at a pixel, or null if there is none. */
	public FacilityNode hit(double x, double y) {
		for (FacilityNode n : FacilityNode.values()) {
			if (n == FacilityNode.ARRIVAL || n == FacilityNode.EXIT) continue;
			double[] c = center(n);
			if (isStorage(n)) {
				double[] s = tankSize();
				if (Math.abs(x - c[0]) <= s[0] / 2 && Math.abs(y - c[1]) <= s[1] / 2) return n;
			} else if (Math.hypot(x - c[0], y - c[1]) <= radius() + 4) {
				return n;
			}
		}
		return null;
	}
}
