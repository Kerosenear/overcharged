package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;
import static name.modid.WorldGenerationChecks.expect;

final class AncientMudChecks {
	static void run() throws Exception {
		double ordinary=0,mud=0,drag=AncientMud.FRICTION*.91;
		for(int tick=0;tick<100;tick++) { ordinary=(ordinary+AncientMud.acceleration(.13f,false))*drag; mud=(mud+AncientMud.acceleration(.13f,true))*drag; }
		expect(Math.abs(mud/ordinary-2)<1e-7,"mud must reach exactly twice normal ground speed");
		int stop=0,iceStop=0; double v=1;
		while(v>.05) { v*=drag;stop++; } v=1;
		while(v>.05) { v*=.98*.91;iceStop++; }
		expect(stop<=5 && iceStop>=25,"mud acquired ice-like inertia");
		expect(AncientMud.acceleration(.13f,false)==.13f && AncientMud.acceleration(0,true)==0,"mud accelerates without input or away from ground");
		try(var in=AncientMudChecks.class.getResourceAsStream("/assets/overcharged/textures/block/ancient_mud.png")) {
			var image=javax.imageio.ImageIO.read(in);expect(image.getWidth()==16 && image.getHeight()==16,"ancient mud texture dimensions");
		}
		for(String biome:List.of("pipes","pathways","default","old_city")) for(int mask=1;mask<16;mask++) {
			var a=new NetherMegaArchitecture.Spec("pipes","pipe",NetherMegaNarrowLayouts.id(mask).getPath().replace("nether_megastructure/layout/",""),mask,0,0,biome,0);
			var floor=NetherMegaNarrowLayouts.template(AssemblyChecks.template(NetherMegaNarrowLayouts.id(mask)),mask);
			Set<BlockPos> footprint=new HashSet<>();for(var b:NetherMegaSupports.solidBlocks(floor)) footprint.add(b.pos());
			var result=NetherMegaAssembly.template(AssemblyChecks::template,new NetherMegaAssembly.Spec(a,0,List.of())); int mudCount=0;
			for(var b:NetherMegaSupports.solidBlocks(result)) if(b.state().is(Blocks.PACKED_MUD)) { expect(footprint.contains(b.pos()),"mud replaced architecture outside layout");mudCount++; }
			expect(biome.equals("pipes") ? mudCount>0 : mudCount==0,"wrong biome mud substitution "+biome+"/"+mask);
		}
		var processor=new NetherMegaFacadeProtection(2,58,1,false);
		expect(processor.relief(new BlockPos(50,59,20)) && !processor.relief(new BlockPos(20,30,20)),"facade protection envelope");
		for(var block:List.of(Blocks.NETHER_BRICKS,Blocks.CHEST,Blocks.OAK_STAIRS,Blocks.NETHER_BRICK_SLAB,Blocks.NETHERRACK,Blocks.BEDROCK))
			expect(!NetherMegaFacadeProtection.replaceable(block.defaultBlockState()),"facade overwrites another object");
		expect(NetherMegaFacadeProtection.replaceable(Blocks.AIR.defaultBlockState()) && NetherMegaFacadeProtection.replaceable(Blocks.LAVA.defaultBlockState()),"facade cannot occupy empty space");
		var pos=new BlockPos(50,59,20); var original=new StructureBlockInfo(pos,Blocks.NETHER_BRICKS.defaultBlockState(),null);
		for(boolean proxy:new boolean[]{false,true}) for(var object:List.of(Blocks.NETHER_BRICKS,Blocks.CHEST,Blocks.OAK_STAIRS,Blocks.BEDROCK,Blocks.AIR,Blocks.LAVA)) {
			var level=(net.minecraft.world.level.LevelReader)java.lang.reflect.Proxy.newProxyInstance(AncientMudChecks.class.getClassLoader(),new Class[]{net.minecraft.world.level.LevelReader.class},
				(instance,method,args) -> { if(method.getName().equals("getBlockState")) return object.defaultBlockState(); throw new AssertionError("unexpected level access "+method); });
			var protection=new NetherMegaFacadeProtection(2,58,1,proxy);
			var processed=protection.processBlock(level,BlockPos.ZERO,BlockPos.ZERO,original,original,new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings());
			expect((processed!=null)==NetherMegaFacadeProtection.replaceable(object.defaultBlockState()),"placement processor overwrites objects in main/proxy piece");
		}
		System.out.println("PASS: ancient mud 2x ground speed, 5-tick vs ice 27-tick braking, 60 biome/layout cases, source PNG and facade object priority.");
	}
}
