package name.modid;

/** Clockwise (seen from above), softly irregular charged rings and free sparks. */
public final class NetherPistonVfx {
	public static final int RINGS = 4, EMISSIONS = 32, VIEW_DISTANCE = 96;
	private static final int[] COUNTS = {36,48,60,30};
	private static final double[] RADII = {.42,.72,1.05,.58}, HEIGHTS = {1.12,1.42,1.9,2.4}, PERIODS = {240,360,480,600};
	public record Sprite(double x,double y,double z,float size,float roll,float alpha,float brightness) {}
	private NetherPistonVfx() {}
	public static int count(int ring) { return COUNTS[ring]; }
	private static double noise(long seed,int ring,int index,int salt) {
		long n = NetherMegaStructure.mix(seed ^ (salt*0x9E3779B97F4A7C15L),ring,index); return (n>>>11)*0x1.0p-53;
	}
	public static Sprite ring(int ring,int index,double ticks,long seed) {
		double phase = noise(seed,ring,index,0)*Math.PI*2;
		double angle = Math.PI*2*((index+(noise(seed,ring,index,1)-.5)*.6)/count(ring)+ticks/PERIODS[ring]);
		double radius = RADII[ring]+(.025+.014*ring)*Math.sin(phase+ticks*Math.PI*2/360);
		double x = .5+Math.cos(angle)*radius, z = .5+Math.sin(angle)*radius;
		double y = HEIGHTS[ring]+Math.sin(angle+ring)*(.035+ring*.025)+.035*Math.sin(phase);
		return new Sprite(x,y,z,(float)((.065+.018*ring)*(.65+.7*noise(seed,ring,index,2))),
			(float)(phase-ticks*Math.PI*2/180),.8f,(float)(.65+.35*noise(seed,ring,index,3)));
	}
	public static Sprite emission(int index,double ticks,long seed) {
		double age = noise(seed,5,index,0)+ticks/180; age -= Math.floor(age);
		double angle = noise(seed,5,index,1)*Math.PI*2+age*2.5;
		double radius = .2+age*(.6+.5*noise(seed,5,index,2));
		return new Sprite(.5+Math.cos(angle)*radius,1+age*(1+noise(seed,5,index,3)),.5+Math.sin(angle)*radius,
			(float)((.045+.06*noise(seed,5,index,4))*(1-age*.6)),(float)(angle-age*5),
			(float)(Math.min(1,age*10)*(1-age)*.7), (float)(.65+.35*noise(seed,5,index,5)));
	}
}
