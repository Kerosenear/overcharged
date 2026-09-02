package name.modid;

import net.minecraft.nbt.CompoundTag;
import javax.imageio.ImageIO;
import java.util.UUID;
import static name.modid.WorldGenerationChecks.expect;

final class NetherPistonChecks {
	static void run() throws Exception {
		for (String name : new String[]{"block/nether_piston_top","block/nether_piston_side","block/nether_piston_bottom","block/nether_piston_inner","particle/nether_piston_01"})
			try (var stream = NetherPistonChecks.class.getResourceAsStream("/assets/overcharged/textures/"+name+".png")) {
				expect(stream!=null,"missing piston asset "+name); var image = ImageIO.read(stream);
				expect(image!=null && image.getWidth()>0 && image.getHeight()>0,"invalid piston PNG");
			}
		UUID a = new UUID(1,1), b = new UUID(2,2); var cycle = new NetherPistonCycle();
		int cues=0;
		for (int tick=0;tick<59;tick++) { expect(!cycle.tick(tick,a),"piston activated before 3 seconds"); if(cycle.chargeCue()) cues++; }
		expect(cues==6,"standing must give an immediate cue and five rising half-second cues");
		expect(cycle.tick(59,a),"piston failed to activate after 60 standing ticks");
		for (int tick=60;tick<459;tick++) expect(!cycle.tick(tick,a) && !cycle.ready(tick),"cooldown was shorter than 20 seconds");
		expect(cycle.ready(459),"cooldown did not expire");
		for (int tick=459;tick<518;tick++) expect(!cycle.tick(tick,a),"recharged piston skipped standing time");
		expect(cycle.tick(518,a),"second launch failed");
		cycle = new NetherPistonCycle();
		for (int tick=0;tick<59;tick++) cycle.tick(tick,a);
		expect(!cycle.tick(59,b),"two entities combined their standing times");
		cycle.tick(60,null);
		for (int tick=61;tick<120;tick++) expect(!cycle.tick(tick,b),"stepping off did not reset charge");
		expect(cycle.tick(120,b),"standing restart failed");
		var restored = new NetherPistonCycle(); restored.restore(cycle.firedAt());
		expect(!restored.ready(519) && restored.ready(520),"saved cooldown changed on reload");
		expect(restored.occupant()==null,"standing timer continued across unload");
		expect(!restored.repairClock(300) && !restored.ready(300),"valid saved cooldown was reset");
		restored.restore(1088249); expect(restored.repairClock(100) && restored.ready(100),"authored future timestamp locks generated piston");
		for(int tick=100;tick<159;tick++) expect(!restored.tick(tick,a),"repaired piston skipped charge");
		expect(restored.tick(159,a),"repaired generated piston cannot fire");
		CompoundTag authored=new CompoundTag(); authored.putString("id","overcharged:nether_piston"); authored.putLong("FiredAt",1130149);
		var fresh=NetherPistonCycle.freshTemplateTag(authored);
		expect(fresh.getLong("FiredAt")==-1 && authored.getLong("FiredAt")==1130149,"template cooldown normalization mutates asset or retains clock");
		for (int i=0;i<=4400;i++) {
			double age = i/10.; float fade = NetherPistonCycle.visibility(100,100+age);
			expect(fade>=0 && fade<=1,"piston particle fade range");
			double extension = NetherPistonCycle.extension(100,100+age);
			expect(extension>=0 && extension<=.5,"head animation bounds");
			if (age>=20 && age<=400) expect(fade==0,"particles emitted during cooldown");
			if (age>=12) expect(extension==0,"head failed to retract");
		}
		expect(NetherPistonCycle.visibility(100,100)==1 && NetherPistonCycle.visibility(100,520)==1,"fade endpoints");
		expect(NetherPistonCycle.visibility(-1,0)==1,"new piston starts discharged");
		for (double gravity : new double[]{.08,.04,.03,.05}) for (double drag : new double[]{.98,.99}) {
			double impulse = NetherPistonFlight.impulse(gravity,drag);
			expect(Math.abs(NetherPistonFlight.apex(impulse,gravity,drag)-50)<1e-8,"launch does not reach 50 blocks");
		}
		expect(NetherPistonFlight.impulse(.08,.98)<3.9,"player impulse exceeds vanilla motion packet range");
		CompoundTag tag = new CompoundTag(); tag.putBoolean("Protected",true); tag.putBoolean("Airborne",true); tag.putDouble("Ceiling",100);
		var flight = new NetherPistonFlight(); flight.load(tag);
		expect(flight.protectedFall() && !flight.landed(false,60),"fall protection expires in flight");
		var saved = flight.save(); var copy = new NetherPistonFlight(); copy.load(saved);
		expect(copy.save().equals(saved),"flight protection not preserved on save/reload");
		expect(copy.landed(true,60) && !copy.protectedFall() && !copy.landed(true,60),"protection is not exactly one landing");
		float minSize=1,maxSize=0,minTint=1,maxTint=0;
		for (long seed : new long[]{1,42,-1}) for (int ring=0;ring<4;ring++) for (int i=0;i<NetherPistonVfx.count(ring);i++) {
			var p = NetherPistonVfx.ring(ring,i,24,seed); var next = NetherPistonVfx.ring(ring,i,24.1,seed);
			expect(p.equals(NetherPistonVfx.ring(ring,i,24,seed)),"piston particle variation flickers");
			expect((p.x()-.5)*(next.z()-.5)-(p.z()-.5)*(next.x()-.5)>0,"ring does not rotate clockwise from above");
			expect(p.roll()!=next.roll(),"individual spark does not rotate");
			expect(p.y()>1 && p.y()<3 && p.alpha()>0 && p.alpha()<=1,"ring outside expected bounds");
			minSize=Math.min(minSize,p.size()); maxSize=Math.max(maxSize,p.size()); minTint=Math.min(minTint,p.brightness()); maxTint=Math.max(maxTint,p.brightness());
		}
		expect(minSize<.05 && maxSize>.14 && minTint<.67 && maxTint>.98,"piston particle size/tint variety missing");
		for (int i=0;i<32;i++) for (int tick=0;tick<360;tick++) {
			var p = NetherPistonVfx.emission(i,tick,42);
			expect(Double.isFinite(p.x()+p.y()+p.z()+p.size()+p.roll()) && p.y()>=1 && p.y()<3 && p.alpha()>=0 && p.alpha()<=1,"invalid free spark");
		}
		System.out.printf(java.util.Locale.ROOT,"PASS: piston 60/400-tick cycle and six standing cues, restart/reload, fade/head animation, eight 50-block physics profiles (living impulse %.6f), one-fall save lifecycle, clockwise rings + spark variety.%n",NetherPistonFlight.impulse(.08,.98));
	}
}
