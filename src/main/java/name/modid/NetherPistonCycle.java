package name.modid;

import java.util.UUID;

/** Server-authoritative timing, separated from the block entity for tests. */
public final class NetherPistonCycle {
	public static final int STAND_TICKS = 60, COOLDOWN_TICKS = 400, FADE_TICKS = 20;
	private UUID occupant;
	private int held;
	private long firedAt = -1;
	public long firedAt() { return firedAt; }
	public UUID occupant() { return occupant; }
	public int heldTicks() { return held; }
	/** An immediate cue, then a rising click every half second. */
	public boolean chargeCue() { return held > 0 && (held == 1 || held % 10 == 0); }
	public boolean ready(long now) { return firedAt < 0 || now >= firedAt + COOLDOWN_TICKS; }
	public void restore(long fired) { firedAt = fired; held = 0; occupant = null; }
	/** Authored structure NBT used to import a timestamp from another world. */
	public boolean repairClock(long now) { if (firedAt <= now) return false; restore(-1); return true; }
	public static net.minecraft.nbt.CompoundTag freshTemplateTag(net.minecraft.nbt.CompoundTag source) {
		if (source == null || !source.getString("id").equals("overcharged:nether_piston")) return source;
		var copy = source.copy(); copy.putLong("FiredAt", -1); return copy;
	}
	public boolean tick(long now, UUID standing) {
		if (!ready(now) || standing == null) { held = 0; occupant = null; return false; }
		if (!standing.equals(occupant)) { occupant = standing; held = 0; }
		if (++held < STAND_TICKS) return false;
		firedAt = now; held = 0; occupant = null; return true;
	}
	public static float visibility(long fired, double now) {
		if (fired < 0 || fired > now) return 1;
		double age = now-fired;
		if (age < FADE_TICKS) return (float)(1-smooth(age/FADE_TICKS));
		return (float)smooth((age-COOLDOWN_TICKS)/FADE_TICKS);
	}
	public static double extension(long fired, double now) {
		if (fired < 0) return 0;
		double age = now-fired;
		if (age < 0 || age >= 12) return 0;
		if (age < 2) return .5*smooth(age/2);
		if (age < 5) return .5;
		return .5*(1-smooth((age-5)/7));
	}
	private static double smooth(double t) { t = Math.max(0,Math.min(1,t)); return t*t*(3-2*t); }
}
