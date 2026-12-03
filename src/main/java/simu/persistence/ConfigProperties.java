package simu.persistence;

import simu.model.DistributionSpec;
import simu.model.DistributionSpec.Kind;
import simu.model.SimulationConfig;
import simu.model.StationConfig;
import simu.model.WasteType;

import java.util.Locale;
import java.util.Properties;

/** Converts a {@link SimulationConfig} to and from {@link Properties}, so it can be written to a text file. */
public final class ConfigProperties {
	private ConfigProperties() { }

	public static Properties toProperties(SimulationConfig c) {
		Properties p = new Properties();
		p.setProperty("duration", num(c.getDuration()));
		p.setProperty("seed", Long.toString(c.getSeed()));
		putDist(p, "arrival", c.getArrival());
		p.setProperty("batch.min", num(c.getMinQuantity()));
		p.setProperty("batch.max", num(c.getMaxQuantity()));
		for (int i = 0; i < c.getMix().length; i++) p.setProperty("mix." + WasteType.values()[i].name(), num(c.getMix()[i]));
		for (int i = 0; i < c.getStorageCapacity().length; i++)
			p.setProperty("storage." + WasteType.values()[i].name(), num(c.getStorageCapacity()[i]));
		for (StationConfig s : c.getStations()) {
			p.setProperty("station." + s.getName() + ".servers", Integer.toString(s.getServers()));
			putDist(p, "station." + s.getName() + ".time", s.getTime());
		}
		p.setProperty("breakdown.mtbf", num(c.getBreakdownMtbf()));
		p.setProperty("breakdown.repair", num(c.getRepairMean()));
		return p;
	}

	/** Missing keys keep their default values, so older files still load. */
	public static SimulationConfig fromProperties(String name, Properties p) {
		SimulationConfig c = new SimulationConfig();
		c.setName(name);
		c.setDuration(d(p, "duration", c.getDuration()));
		c.setSeed((long) d(p, "seed", c.getSeed()));
		c.setArrival(dist(p, "arrival", c.getArrival()));
		c.setMinQuantity(d(p, "batch.min", c.getMinQuantity()));
		c.setMaxQuantity(d(p, "batch.max", c.getMaxQuantity()));
		for (int i = 0; i < c.getMix().length; i++)
			c.getMix()[i] = d(p, "mix." + WasteType.values()[i].name(), c.getMix()[i]);
		for (int i = 0; i < c.getStorageCapacity().length; i++)
			c.getStorageCapacity()[i] = d(p, "storage." + WasteType.values()[i].name(), c.getStorageCapacity()[i]);
		for (StationConfig s : c.getStations()) {
			s.setServers((int) d(p, "station." + s.getName() + ".servers", s.getServers()));
			s.setTime(dist(p, "station." + s.getName() + ".time", s.getTime()));
		}
		c.setBreakdownMtbf(d(p, "breakdown.mtbf", c.getBreakdownMtbf()));
		c.setRepairMean(d(p, "breakdown.repair", c.getRepairMean()));
		return c;
	}

	private static String num(double v) { return String.format(Locale.US, "%s", v); }

	private static void putDist(Properties p, String key, DistributionSpec s) {
		p.setProperty(key + ".kind", s.getKind().name());
		p.setProperty(key + ".mean", num(s.getMean()));
		p.setProperty(key + ".spread", num(s.getSpread()));
	}

	private static DistributionSpec dist(Properties p, String key, DistributionSpec fallback) {
		Kind kind;
		try {
			kind = Kind.valueOf(p.getProperty(key + ".kind", fallback.getKind().name()));
		} catch (IllegalArgumentException e) {
			kind = fallback.getKind();
		}
		return new DistributionSpec(kind, d(p, key + ".mean", fallback.getMean()), d(p, key + ".spread", fallback.getSpread()));
	}

	private static double d(Properties p, String key, double fallback) {
		String v = p.getProperty(key);
		if (v == null) return fallback;
		try {
			return Double.parseDouble(v.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
