package simu.view;

import org.junit.jupiter.api.Test;
import simu.model.FacilityNode;

import static org.junit.jupiter.api.Assertions.*;

class FlowLayoutTest {
	private final FlowLayout layout = new FlowLayout(900, 500);

	@Test
	void pathStartsAndEndsAtNodeCentres() {
		for (FacilityNode[] pipe : FlowLayout.PIPES) {
			double[][] p = layout.path(pipe[0], pipe[1]);
			double[] a = layout.center(pipe[0]), b = layout.center(pipe[1]);
			double[] last = p[p.length - 1];
			assertEquals(a[0], p[0][0], 0.001, "start x of " + pipe[0] + "->" + pipe[1]);
			assertEquals(a[1], p[0][1], 0.001, "start y of " + pipe[0] + "->" + pipe[1]);
			assertEquals(b[0], last[0], 0.001, "end x of " + pipe[0] + "->" + pipe[1]);
			// the exit is a vertical edge: a route leaves the picture at its own height
			double endY = pipe[1] == FacilityNode.EXIT ? a[1] : b[1];
			assertEquals(endY, last[1], 0.001, "end y of " + pipe[0] + "->" + pipe[1]);
		}
	}

	@Test
	void pathSegmentsAreAxisAligned() {
		for (FacilityNode[] pipe : FlowLayout.PIPES) {
			double[][] p = layout.path(pipe[0], pipe[1]);
			for (int i = 1; i < p.length; i++) {
				boolean horizontal = Math.abs(p[i][1] - p[i - 1][1]) < 1e-9;
				boolean vertical = Math.abs(p[i][0] - p[i - 1][0]) < 1e-9;
				assertTrue(horizontal || vertical, "diagonal segment in " + pipe[0] + "->" + pipe[1]);
			}
		}
	}

	@Test
	void pointAtEnds() {
		double[][] p = layout.path(FacilityNode.SORTING, FacilityNode.PLASTIC);
		double[] first = p[0], last = p[p.length - 1];
		assertArrayEquals(first, FlowLayout.pointAt(p, 0), 1e-9);
		assertArrayEquals(last, FlowLayout.pointAt(p, 1), 1e-9);
		assertArrayEquals(last, FlowLayout.pointAt(p, 1.7), 1e-9);
		assertArrayEquals(first, FlowLayout.pointAt(p, -1), 1e-9);
	}

	@Test
	void hitFindsSortingAndMissesEmptySpace() {
		double[] c = layout.center(FacilityNode.SORTING);
		assertEquals(FacilityNode.SORTING, layout.hit(c[0], c[1]));
		assertNull(layout.hit(1, 1));
	}

	@Test
	void scalesWithoutErrors() {
		double[][] sizes = {{120, 80}, {900, 500}, {3000, 600}};
		for (double[] s : sizes) {
			FlowLayout l = new FlowLayout(s[0], s[1]);
			for (FacilityNode n : FacilityNode.values()) {
				double[] c = l.center(n);
				assertTrue(Double.isFinite(c[0]) && Double.isFinite(c[1]), n + " at " + s[0] + "x" + s[1]);
			}
			assertTrue(l.radius() >= 14 && l.radius() <= 30, "radius " + l.radius());
		}
	}
}
