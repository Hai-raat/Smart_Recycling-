package simu.model;

import eduni.distributions.ContinuousGenerator;
import org.junit.jupiter.api.Test;
import simu.model.DistributionSpec.Kind;

import static org.junit.jupiter.api.Assertions.*;

class DistributionSpecTest {
	private double sampleMean(DistributionSpec spec) {
		ContinuousGenerator g = spec.createGenerator(12345);
		double sum = 0;
		int n = 100000;
		for (int i = 0; i < n; i++) sum += g.sample();
		return sum / n;
	}

	@Test
	void everyKindHasTheRequestedMean() {
		assertEquals(5, sampleMean(new DistributionSpec(Kind.NORMAL, 5, 1)), 0.1);
		assertEquals(5, sampleMean(new DistributionSpec(Kind.EXPONENTIAL, 5, 1)), 0.15);
		assertEquals(5, sampleMean(new DistributionSpec(Kind.UNIFORM, 5, 2)), 0.1);
		assertEquals(5, sampleMean(new DistributionSpec(Kind.ERLANG, 5, 3)), 0.15);
		assertEquals(5, sampleMean(new DistributionSpec(Kind.LOGNORMAL, 5, 2)), 0.15);
	}

	@Test
	void sampledTimesAreAlwaysPositive() {
		ContinuousGenerator g = new DistributionSpec(Kind.NORMAL, 1, 3).createGenerator(1);
		for (int i = 0; i < 10000; i++) assertTrue(DistributionSpec.sample(g) > 0);
	}

	@Test
	void invalidParametersAreRejectedWithAMessage() {
		assertThrows(IllegalArgumentException.class, () -> new DistributionSpec(Kind.NORMAL, 0, 1).validate("x"));
		assertThrows(IllegalArgumentException.class, () -> new DistributionSpec(Kind.NORMAL, 5, 0).validate("x"));
		assertThrows(IllegalArgumentException.class, () -> new DistributionSpec(Kind.UNIFORM, 5, 5).validate("x"));
		assertThrows(IllegalArgumentException.class, () -> new DistributionSpec(Kind.ERLANG, 5, 2.5).validate("x"));
		new DistributionSpec(Kind.EXPONENTIAL, 5, 0).validate("x");     // spread is not used: must be accepted
	}

	@Test
	void copyIsIndependent() {
		DistributionSpec a = new DistributionSpec(Kind.NORMAL, 5, 1);
		DistributionSpec b = a.copy();
		b.setMean(9);
		assertEquals(5, a.getMean(), 0);
	}
}
