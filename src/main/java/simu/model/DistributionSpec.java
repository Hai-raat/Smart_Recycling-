package simu.model;

import eduni.distributions.*;

/**
 * A user-selectable probability distribution described by a kind, a mean and one spread value.
 * Used for arrival intervals and processing times, so the user can change both the
 * distribution and its parameters.
 */
public class DistributionSpec {

	/** Available distributions. {@code spreadHint} tells the user what the spread value means. */
	public enum Kind {
		NORMAL("Normal", "Std-dev"),
		EXPONENTIAL("Exponential", "(not used)"),
		UNIFORM("Uniform", "+/- width"),
		ERLANG("Erlang", "Shape k (whole number)"),
		LOGNORMAL("Log-normal", "Std-dev");

		private final String label, spreadHint;
		Kind(String label, String spreadHint) { this.label = label; this.spreadHint = spreadHint; }
		public String getLabel() { return label; }
		public String getSpreadHint() { return spreadHint; }
		@Override public String toString() { return label; }
	}

	private static final double MIN_SAMPLE = 0.05;   // simulated times must stay positive

	private Kind kind;
	private double mean;
	private double spread;

	public DistributionSpec(Kind kind, double mean, double spread) {
		this.kind = kind; this.mean = mean; this.spread = spread;
	}

	public Kind getKind() { return kind; }
	public double getMean() { return mean; }
	public double getSpread() { return spread; }
	public void setKind(Kind kind) { this.kind = kind; }
	public void setMean(double mean) { this.mean = mean; }
	public void setSpread(double spread) { this.spread = spread; }

	public DistributionSpec copy() { return new DistributionSpec(kind, mean, spread); }

	/** @throws IllegalArgumentException with a message that names {@code what} if the values do not fit the kind */
	public void validate(String what) {
		if (!(mean > 0)) throw new IllegalArgumentException(what + ": mean must be positive");
		switch (kind) {
		case NORMAL: case LOGNORMAL:
			if (!(spread > 0)) throw new IllegalArgumentException(what + ": std-dev must be positive");
			break;
		case UNIFORM:
			if (!(spread > 0) || spread >= mean)
				throw new IllegalArgumentException(what + ": +/- width must be positive and smaller than the mean");
			break;
		case ERLANG:
			if (spread < 1 || spread != Math.rint(spread))
				throw new IllegalArgumentException(what + ": Erlang shape must be a whole number of at least 1");
			break;
		default: break;
		}
	}

	/** Build a random generator for this distribution. */
	public ContinuousGenerator createGenerator(long seed) {
		switch (kind) {
		case NORMAL:      return new Normal(mean, spread * spread, seed);
		case EXPONENTIAL: return new Negexp(mean, seed);
		case UNIFORM:     return new Uniform(mean - spread, mean + spread, seed);
		case ERLANG:
			// eduni's Erlang passes its two arguments to the sampler swapped: the FIRST argument is the
			// scale of each phase and the SECOND is the number of phases k. Mean = scale * k.
			return new Erlang(mean / spread, spread, seed);
		case LOGNORMAL: {
			// eduni's LogNormal takes the parameters of the underlying normal distribution
			double sigma2 = Math.log(1 + (spread * spread) / (mean * mean));
			return new LogNormal(Math.log(mean) - sigma2 / 2, sigma2, seed);
		}
		default: throw new IllegalStateException("Unknown distribution " + kind);
		}
	}

	/** Draw one value, never smaller than a small positive minimum. */
	public static double sample(ContinuousGenerator g) { return Math.max(MIN_SAMPLE, g.sample()); }

	@Override
	public String toString() { return kind.getLabel() + "(mean=" + mean + ", spread=" + spread + ")"; }
}
