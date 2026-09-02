package name.modid;

/** Pure, deterministic effect preset. Coordinates are relative to the block's minimum corner.
 * Keeping animation math independent of rendering allows geometry/LOD regression tests. */
public final class NetherCrystalVfx {
	public static final double START_Y = .5, HEIGHT = 30, ORB_Y = 31;
	public static final double TURNS = 2.25, TRAVEL_TICKS = 720, ORB_RADIUS = .85;
	public static final double STRAND_SCATTER = .34, SIZE_VARIATION = .35, ROLL_SWAY = .35;
	public static final double EMISSION_TICKS = 180, EMISSION_REACH = 1.8;
	public static final double BASE_SIZE = .23, TIP_SIZE = .075;
	public static final float MIN_BRIGHTNESS = .65f, MAX_BRIGHTNESS = 1f;
	public static final int SAMPLES_PER_STRAND = 180, ORB_MOTES = 64, RAYS = 28;
	public static final int EMISSIONS_PER_STRAND = 32;
	public static final int FRAME_COUNT = 3, FRAME_TICKS = 4;
	public static final int VIEW_DISTANCE = 512, MAX_VISIBLE = 12;
	public static final int COLOR = 0x89F5C5;
	private NetherCrystalVfx() {}
	public record Point(double x, double y, double z, float size) {}
	public record Particle(Point point, double progress, float roll, float alpha) {}
	public static double progress(int index, int count, double ticks) {
		double value = index/(double)count + ticks/TRAVEL_TICKS;
		return value-Math.floor(value);
	}
	public static Point strand(int lane, double t, double seed) {
		// Both sides share the same pitch; each side has two close, parallel strands.
		double radius = .56*(1-t)+.20*t + .75*Math.sin(Math.PI*t);
		double angle = (lane/2)*Math.PI + (lane%2 == 0 ? -.25 : .25) + t*Math.PI*2*TURNS;
		double tremor = Math.sin(t*39+seed)*.025*Math.sin(Math.PI*t);
		return new Point(.5+(radius+tremor)*Math.cos(angle),START_Y+t*(HEIGHT-START_Y),
			.5+(radius+tremor)*Math.sin(angle),(float)(BASE_SIZE*Math.pow(1-t,.85)+TIP_SIZE));
	}
	/** Per-particle attributes are hashed once conceptually, never rerolled per
	 * frame. LOD skips original indices instead of changing particle identities. */
	public static Particle strandParticle(int lane, int index, double ticks, long seed) {
		long key = particleKey(seed,lane,index);
		double t = wrap((index+(random(key,0)-.5)*.85)/SAMPLES_PER_STRAND + ticks/TRAVEL_TICKS);
		Point center = strand(lane,t,(seed&65535)*.001);
		double phase = random(key,1)*Math.PI*2;
		double envelope = Math.min(1,t*25);
		double scatter = center.size*STRAND_SCATTER*envelope;
		double dx = scatter*((random(key,2)*2-1)*.7 + Math.sin(t*Math.PI*6+phase)*.3);
		double dz = scatter*((random(key,3)*2-1)*.7 + Math.cos(t*Math.PI*4+phase)*.3);
		float size = center.size*(float)(1+SIZE_VARIATION*(random(key,4)*2-1));
		float roll = (float)(random(key,5)*Math.PI*2+ROLL_SWAY*Math.sin(t*Math.PI*4+phase));
		float alpha = (float)(Math.min(1,t*80)*Math.min(1,(1-t)*24));
		return new Particle(new Point(center.x+dx,center.y,center.z+dz,size),t,roll,alpha);
	}
	/** Small flakes detach all along the four streams and drift outward/upward.
	 * Their finite, staggered lifetimes need no simulation or accumulating queue. */
	public static Particle emission(int lane, int index, double ticks, long seed) {
		long key = particleKey(seed ^ 0x454D495353494F4EL,lane,index);
		double age = wrap(random(key,0)+ticks/EMISSION_TICKS);
		double height = .03 + .91*random(key,1);
		Point source = strand(lane,height,(seed&65535)*.001);
		double direction = Math.atan2(source.z-.5,source.x-.5)+(random(key,2)-.5)*1.2;
		double reach = age*(.5+(EMISSION_REACH-.5)*random(key,3));
		double curl = Math.sin(age*Math.PI)*.16*(random(key,4)*2-1);
		Point p = new Point(source.x+Math.cos(direction)*reach-Math.sin(direction)*curl,
			source.y+age*(.4+random(key,5)*1.1),source.z+Math.sin(direction)*reach+Math.cos(direction)*curl,
			(float)((.08+.10*random(key,6))*(1-age*.7)));
		return new Particle(p,age,(float)(random(key,7)*Math.PI*2+age*(random(key,8)*2-1)),
			(float)(.7*Math.min(1,age*12)*Math.pow(1-age,1.3)));
	}
	/** 03 -> 02 -> 01, with a stable phase per particle instead of a synchronized flash. */
	public static int animationFrame(double ticks,int lane,int index,long seed) {
		int phase=(int)(random(particleKey(seed,lane,index),9)*FRAME_COUNT);
		return Math.floorMod((int)Math.floor(ticks/FRAME_TICKS)+phase,FRAME_COUNT);
	}
	/** Neutral tint preserves the supplied cold-green hue; stable per sprite,
	 * shared by all three texture passes so crossfades never flash. */
	public static float brightness(int lane, int index, long seed) {
		return MIN_BRIGHTNESS+(MAX_BRIGHTNESS-MIN_BRIGHTNESS)*(float)random(particleKey(seed,lane,index),10);
	}
	private static long particleKey(long seed, int lane, int index) {
		return seed ^ (lane+1)*0x9E3779B97F4A7C15L ^ (index+1)*0x632BE59BD9B4E019L;
	}
	private static double random(long key, int salt) {
		long value=key+salt*0x9E3779B97F4A7C15L;
		value=(value^(value>>>30))*0xBF58476D1CE4E5B9L;
		value=(value^(value>>>27))*0x94D049BB133111EBL;
		return ((value^(value>>>31))>>>11)*0x1.0p-53;
	}
	private static double wrap(double value) { return value-Math.floor(value); }
	public static double moteProgress(int index,double ticks) {
		// Keep the already-approved orb motion independent of the slower streams.
		return wrap(index/(double)ORB_MOTES+ticks*.75/180);
	}
	public static Point mote(int index, double ticks) {
		double age = moteProgress(index,ticks), phase = index*2.399963229728653;
		double vertical = 1-2*((index*.61803398875)%1), horizontal = Math.sqrt(1-vertical*vertical);
		double radius = ORB_RADIUS + age*2.8;
		return new Point(.5+Math.cos(phase)*horizontal*radius,ORB_Y+vertical*radius+age*.5,
			.5+Math.sin(phase)*horizontal*radius,(float)(.18*(1-age)+.035));
	}
}
