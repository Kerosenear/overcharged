package name.modid;

import javax.imageio.ImageIO;
import java.util.HashSet;
import java.util.Set;
import static name.modid.WorldGenerationChecks.expect;

final class NetherCrystalChecks {
	static void run() throws Exception {
		for (String asset : new String[]{"block/nether_crystal_top","block/nether_crystal_side","particle/nether_crystal"}) {
			try (var stream=NetherCrystalChecks.class.getResourceAsStream("/assets/overcharged/textures/"+asset+".png")) {
				expect(stream!=null,"missing supplied texture "+asset);
				var image=ImageIO.read(stream); expect(image!=null && image.getWidth()>0 && image.getHeight()>0,"invalid PNG "+asset);
				if(asset.equals("particle/nether_crystal")) {
					expect(image.getWidth()==8 && image.getHeight()==24,"crystal animation must be three vertical 8x8 frames");
					Set<Integer> frames=new HashSet<>();
					for(int frame=0;frame<3;frame++) { int hash=1,visible=0;
						for(int y=0;y<8;y++) for(int x=0;x<8;x++) { int pixel=image.getRGB(x,y+frame*8),alpha=pixel>>>24;
							expect(alpha==0 || alpha==255,"crystal frame was blurred while building the sheet");
							hash=31*hash+pixel;if(alpha!=0)visible++;
						}
						expect(visible>0,"empty crystal animation frame "+frame);frames.add(hash);
					}
					expect(frames.size()==3,"crystal animation frames are not distinct");
				}
			}
		}
		for(int lane=0;lane<9;lane++) for(int i=0;i<32;i++) {
			int frame=NetherCrystalVfx.animationFrame(100,lane,i,42);
			expect(frame>=0 && frame<3 && frame==NetherCrystalVfx.animationFrame(100,lane,i,42),"unstable crystal animation frame");
			expect(NetherCrystalVfx.animationFrame(100+NetherCrystalVfx.FRAME_TICKS,lane,i,42)==(frame+1)%3,"crystal animation did not advance");
		}
		double lastSize=Double.POSITIVE_INFINITY;
		for (int i=0;i<=1000;i++) {
			double t=i/1000.0; var a=NetherCrystalVfx.strand(0,t,12); var b=NetherCrystalVfx.strand(2,t,12);
			expect(Math.abs(a.x()+b.x()-1)<1e-9 && Math.abs(a.z()+b.z()-1)<1e-9,"opposite pairs lost symmetry");
			expect(a.size()<=lastSize && a.size()>0,"strands do not taper"); lastSize=a.size();
			expect(a.y()>=.5 && a.y()<=30,"strand height");
		}
		expect(NetherCrystalVfx.strand(0,1,0).y()+1==NetherCrystalVfx.ORB_Y,"orb must be one above strands");
		for (int stride=1;stride<=4;stride++) for(int i=0;i<180/stride;i++) {
			double t=NetherCrystalVfx.progress(i,180/stride,10), next=NetherCrystalVfx.progress(i,180/stride,10.5);
			expect(next>t || t>.99,"particles must rise between render frames");
			expect(Math.abs(t-NetherCrystalVfx.progress(i,180/stride,10+72000))<1e-10,"animation time wrapping");
		}
		for(int i=0;i<NetherCrystalVfx.ORB_MOTES;i++) {
			var p=NetherCrystalVfx.mote(i,73); expect(Double.isFinite(p.x()+p.y()+p.z()) && p.size()>0,"invalid orb mote");
			double oldAge=i/(double)NetherCrystalVfx.ORB_MOTES+73*.75/180;
			expect(Math.abs(NetherCrystalVfx.moteProgress(i,73)-(oldAge-Math.floor(oldAge)))<1e-12,"orb speed changed with strands");
		}
		checkOrganicParticles();
		System.out.println("PASS: one three-frame crystal sprite, four paired strands, 30/31 heights, taper and continuous LOD motion.");
	}
	private static void checkOrganicParticles() {
		expect(NetherCrystalVfx.TRAVEL_TICKS==720,"strand ascent should take 36 seconds");
		expect(NetherCrystalVfx.VIEW_DISTANCE==512,"landmark visibility must extend to 512 blocks");
		expect(NetherCrystalVfx.strand(0,0,0).size()<.31,"strand root sprites must be smaller");
		float darkest=1, lightest=0;
		int shifted=0, tilted=0, resized=0;
		for(long seed : new long[]{0,42,-9223372036854770000L}) for(int lane=0;lane<4;lane++) {
			for(int i=0;i<NetherCrystalVfx.SAMPLES_PER_STRAND;i++) {
				var p=NetherCrystalVfx.strandParticle(lane,i,73.25,seed);
				var next=NetherCrystalVfx.strandParticle(lane,i,73.26,seed);
				valid(p);
				float brightness=NetherCrystalVfx.brightness(lane,i,seed);
				expect(brightness>=NetherCrystalVfx.MIN_BRIGHTNESS && brightness<=NetherCrystalVfx.MAX_BRIGHTNESS,"brightness outside safe tint range");
				expect(brightness==NetherCrystalVfx.brightness(lane,i,seed),"brightness not stable");
				darkest=Math.min(darkest,brightness); lightest=Math.max(lightest,brightness);
				expect(p.equals(NetherCrystalVfx.strandParticle(lane,i,73.25,seed)),"random attributes flicker between identical frames");
				var wrapped=NetherCrystalVfx.strandParticle(lane,i,73.25+72000,seed);
				expect(distance(p.point(),wrapped.point())<1e-8 && Math.abs(p.roll()-wrapped.roll())<1e-5,"wrapped animation jumps");
				var center=NetherCrystalVfx.strand(lane,p.progress(),(seed&65535)*.001);
				double offset=distance(p.point(),center);
				expect(offset<=Math.sqrt(2)*center.size()*NetherCrystalVfx.STRAND_SCATTER+1e-6,"particle escaped its strand envelope");
				expect(p.point().size()>=center.size()*.649 && p.point().size()<=center.size()*1.351,"particle size outside preset range");
				if(offset>.005) shifted++; if(Math.abs(p.roll())>.2) tilted++;
				if(Math.abs(p.point().size()-center.size())>.01) resized++;
				if(next.progress()>p.progress()) {
					expect(distance(p.point(),next.point())<.01,"randomization produces a frame-to-frame teleport");
					expect(Math.abs(next.point().y()-p.point().y()-(NetherCrystalVfx.HEIGHT-NetherCrystalVfx.START_Y)*.01/720)<1e-9,"wrong ascent velocity");
				}
				if(seed==42) expect(!p.equals(NetherCrystalVfx.strandParticle(lane,i,73.25,43)),"different crystals share identical noise");
			}
			for(int i=0;i<NetherCrystalVfx.EMISSIONS_PER_STRAND;i++) {
				var p=NetherCrystalVfx.emission(lane,i,25,seed); valid(p);
				expect(p.equals(NetherCrystalVfx.emission(lane,i,25,seed)),"emission not deterministic");
				var wrapped=NetherCrystalVfx.emission(lane,i,72025,seed);
				expect(distance(p.point(),wrapped.point())<1e-8,"emission time wrap jumps");
				double start=25-p.progress()*NetherCrystalVfx.EMISSION_TICKS;
				var early=NetherCrystalVfx.emission(lane,i,start+.2*NetherCrystalVfx.EMISSION_TICKS,seed);
				var late=NetherCrystalVfx.emission(lane,i,start+.6*NetherCrystalVfx.EMISSION_TICKS,seed);
				expect(late.point().y()>early.point().y() && radius(late.point())>radius(early.point()),"emission must detach outward and upward");
				var end=NetherCrystalVfx.emission(lane,i,start+.99999*NetherCrystalVfx.EMISSION_TICKS,seed);
				expect(end.alpha()<.001,"emission does not fade before recycling");
			}
		}
		expect(shifted>1800 && tilted>1800 && resized>1000,"insufficient variation in position/roll/scale");
		expect(darkest<.67 && lightest>.98,"brightness distribution missing dark or light particles");
		System.out.println("PASS: 2160 stable scattered/rotated/scaled stream particles; 384 outward emissions, staggered frame animation, fade, period and unchanged orb speed.");
	}
	private static void valid(NetherCrystalVfx.Particle p) {
		expect(Double.isFinite(p.point().x()+p.point().y()+p.point().z()+p.point().size()+p.roll()+p.alpha()),"nonfinite particle");
		expect(p.point().size()>0 && p.alpha()>=0 && p.alpha()<=1 && p.progress()>=0 && p.progress()<1,"invalid particle lifetime/size");
	}
	private static double radius(NetherCrystalVfx.Point p) { return Math.hypot(p.x()-.5,p.z()-.5); }
	private static double distance(NetherCrystalVfx.Point a,NetherCrystalVfx.Point b) {
		return Math.sqrt(Math.pow(a.x()-b.x(),2)+Math.pow(a.y()-b.y(),2)+Math.pow(a.z()-b.z(),2));
	}
}
