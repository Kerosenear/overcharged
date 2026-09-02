package name.modid.client.clouds;

/** Pure, world-coordinate cloud field. No chunks, entities or world seed access. */
public final class CloudField {
	public static final long STATE_TICKS = 8400; // Seven minutes, including the transition.
	public static final double WIND_X = 0.030;
	public static final double WIND_Z = 0.008;

	public enum Preset {
		CLEAR("clear", .87, 12, 0, 0, 16),
		CIRRUS("cirrus", .49, 4, 0, 1, 8),
		SCATTERED("scattered", .57, 40, 0, 0, 32),
		CUMULUS("cumulus", .49, 144, 0, 0, 64),
		BANDS("bands", .53, 48, 0, 1, 32),
		OVERCAST("overcast", .32, 88, 1, 0, 96),
		MIXED("mixed", .53, 104, 0, 0, 56);

		public final String id;
		private final State state;
		Preset(String id, double threshold, double thickness, double sheet, double bands, double relief) {
			this.id = id;
			this.state = new State(threshold, thickness, sheet, bands, relief);
		}
		public State state() { return state; }
	}

	public record State(double threshold, double thickness, double sheet, double bands, double relief) {
		public State blend(State other, double weight) {
			return new State(lerp(threshold, other.threshold, weight),
				lerp(thickness, other.thickness, weight), lerp(sheet, other.sheet, weight), lerp(bands, other.bands, weight),
				lerp(relief, other.relief, weight));
		}
	}

	public record Column(int bottom, int top) {
		public static final Column EMPTY = new Column(0, 0);
		public int thickness() { return top - bottom; }
		public boolean empty() { return top == bottom; }
	}

	private CloudField() {}

	public static State stateAt(long ticks, double rain, double thunder, Preset override) {
		ticks = Math.max(0, ticks);
		long period = Math.floorDiv(ticks, STATE_TICKS);
		double progress = Math.floorMod(ticks, STATE_TICKS) / (double) STATE_TICKS;
		// Hold the new weather for most of the period, changing gently over its first two minutes.
		// A new world starts with its complete first sky, not a two-minute build-up from an empty one.
		State clear = override != null ? override.state : period == 0 ? presetAt(0).state
			: presetAt(period - 1).state.blend(presetAt(period).state, smooth(progress * 3.5));
		State wet = new State(.28, lerp(104, 208, clamp(thunder)), .75, 0, lerp(88, 112, clamp(thunder)));
		return clear.blend(wet, smooth(rain));
	}

	public static Preset presetAt(long period) {
		return Preset.values()[(int) Math.floor(hash(period, 71, 0x43a12L) * Preset.values().length)];
	}

	/** Column height in blocks, snapped to terraces. All LODs sample this same single-layer field. */
	public static int height(double x, double z, State state) {
		return column(x, z, state).thickness();
	}

	/** Independent bottom relief and body thickness prevent a flat underside in an overcast sky. */
	public static Column column(double x, double z, State state) {
		double regional = noise(x / 960, z / 960, 103);
		double lumps = noise(x / 108, z / 108, 311) * .72 + noise(x / 36, z / 36, 557) * .28;
		double sheet = noise(x / 280, z / 280, 631) * .60 + lumps * .40;
		double bands = noise((x + z * .25) / 300, z / 64, 739) * .80 + lumps * .20;
		double shape = lerp(lerp(lumps, sheet, state.sheet), bands, state.bands);
		double density = shape * .78 + regional * .22;
		if (density <= state.threshold) return Column.EMPTY;
		double relief = noise(x / 180, z / 180, 827) * .7 + noise(x / 60, z / 60, 859) * .3;
		int bottom = 8 * (int) Math.floor((relief - .5) * state.relief / 8);
		double body = noise(x / 240, z / 240, 919) * .75 + lumps * .25;
		double edge = smooth((density - state.threshold) / .12);
		// Coverage no longer makes nearly every occupied cell a four-block skin.
		int terrace = state.thickness >= 48 ? 8 : 4;
		int thickness = 8 + terrace * (int) (state.thickness * (.35 + .65 * body) * (.65 + .35 * edge) / terrace);
		return new Column(bottom, bottom + thickness);
	}

	public record SkySample(double coverage, double occlusion) {}

	/** Coverage controls cloud colour regardless of altitude; occlusion only affects light below clouds. */
	public static SkySample sampleSky(double x, double z, double cameraY, State state) {
		double total = 0, covered = 0, weights = 0;
		for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
			double weight = 1.0 / (1 + dx * dx + dz * dz);
			Column cloud = column(x + dx * 192, z + dz * 192, state);
			double shadow = cloud.empty() ? 0 : (.35 + .65 * clamp(cloud.thickness() / 100.0))
				* smooth((cloud.top - cameraY) / 24.0);
			total += weight * shadow;
			// A wider area represents visible sky coverage without coupling colour to the player's height.
			if (!column(x + dx * 384, z + dz * 384, state).empty()) covered += weight;
			weights += weight;
		}
		return new SkySample(clamp(covered / weights), clamp(total / weights));
	}

	public static double skyOcclusion(double x, double z, double cameraY, State state) {
		return sampleSky(x, z, cameraY, state).occlusion;
	}

	public static float colorMultiplier(double coverage, double thunder) {
		return (float) ((1 - .38 * smooth(coverage)) * (1 - .12 * clamp(thunder)));
	}

	static double noise(double x, double z, long salt) {
		long ix = (long) Math.floor(x), iz = (long) Math.floor(z);
		double fx = smooth(x - ix), fz = smooth(z - iz);
		return lerp(lerp(hash(ix, iz, salt), hash(ix + 1, iz, salt), fx),
			lerp(hash(ix, iz + 1, salt), hash(ix + 1, iz + 1, salt), fx), fz);
	}

	private static double hash(long x, long z, long salt) {
		long h = x * 341873128712L + z * 132897987541L + salt;
		h = (h ^ h >>> 33) * 0xff51afd7ed558ccdL;
		h = (h ^ h >>> 33) * 0xc4ceb9fe1a85ec53L;
		return ((h ^ h >>> 33) >>> 11) * 0x1.0p-53;
	}
	public static double smooth(double value) { double t = clamp(value); return t * t * (3 - 2 * t); }
	private static double clamp(double value) { return Math.max(0, Math.min(1, value)); }
	private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
}
