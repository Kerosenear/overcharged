package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import java.util.*;
import static name.modid.WorldGenerationChecks.*;

final class NetherRoomExpansionChecks {
	private static final Map<ResourceLocation,StructureTemplate> TOWERS=new HashMap<>();
	static void run() throws Exception { probabilities(); towers(); multipleRooms(); solids(); clusters(); }
	private static StructureTemplate template(ResourceLocation id) {
		return TOWERS.containsKey(id) ? TOWERS.get(id) : AssemblyChecks.template(id);
	}
	private static void probabilities() {
		int tower1=0,tower2=0,ordinary=0,ordinarySolid=0,upper1=0,upper2=0;
		for(int i=0;i<100000;i++) {
			var a=new NetherMegaArchitecture.Spec("open_1","open_1","dead_end_small",1,0,0,"default",0,i,-i,i);
			var spec=NetherMegaAssembly.spec(a,new NetherMegaRooms.Settings(1,0,1),List.of());
			int variant=spec.roomVariant(0);
			int upper=NetherMegaAssembly.spec(a,new NetherMegaRooms.Settings(1,0,1),List.of(),58).roomVariant(0);
			if(upper==1) upper1++; if(upper==2) upper2++;
			if(variant==1) tower1++; else if(variant==2) tower2++; else { ordinary++; if(spec.solidRooms()!=0) ordinarySolid++; }
			if(variant!=0) expect(spec.solidRooms()==spec.rooms(),"tower did not get solid_small");
			if(i<100) expect(spec.equals(NetherMegaAssembly.Spec.load(spec.save())),"room decisions failed NBT roundtrip");
		}
		expect(tower1>4700 && tower1<5300 && tower2>4700 && tower2<5300,"room tower 10% / equal variants distribution");
		expect(Math.abs(ordinarySolid/(double)ordinary-.2)<.01,"ordinary solid_small chance");
		expect(upper1>24000 && upper1<26000 && upper2>24000 && upper2<26000,"floor two towers must be 50%, equally weighted");
		System.out.println("PASS: floor-two tower variants="+upper1+"/"+upper2+" per 100000 rooms.");
		var a=new NetherMegaArchitecture.Spec("open_1","open_1","dead_end_small",1,0,0,"default",0);
		var legacy=new NetherMegaAssembly.Spec(a,1,List.of()).save(); legacy.remove("RoomVariants"); legacy.remove("SolidRooms");
		var loaded=NetherMegaAssembly.Spec.load(legacy); expect(loaded.roomVariants()==0 && loaded.solidRooms()==0,"legacy rooms changed");
		System.out.println("PASS: room towers="+tower1+"/"+tower2+" per 100000, ordinary solid_small="+ordinarySolid+"/"+ordinary+", saved choices and legacy defaults.");
	}
	private static void towers() throws Exception {
		for(int v=1;v<=2;v++) {
			var id=NetherMegaRooms.design("tower_"+v);
			try(var stream=NetherRoomExpansionChecks.class.getResourceAsStream("/data/overcharged/structure/"+id.getPath()+".nbt")) {
				var tag=NbtIo.readCompressed(stream,NbtAccounter.unlimitedHeap()); var palette=tag.getList("palette",10); int found=0;
				// Standalone checks do not initialize Fabric's custom block registry.
				// Keep the authored piston BE NBT, using a beacon in this private copy.
				for(int i=0;i<palette.size();i++) if(palette.getCompound(i).getString("Name").equals("overcharged:nether_piston")) {
					palette.getCompound(i).putString("Name","minecraft:beacon"); found++;
				}
				expect(found==1,"tower piston palette missing"); var t=new StructureTemplate(); t.load(BuiltInRegistries.BLOCK.asLookup(),tag); TOWERS.put(id,t);
			}
		}
		var loot=new NetherMegaLoot.Settings(0,0,0,0,0,0,1,1,0); int cases=0,chests=0;
		reference();
		for(String set : List.of("open_1","open_2","closed_1","closed_2","ribcage","alley")) for(int mask=1;mask<16;mask++) {
			String module=NetherMegaStructure.templateForMask(mask,false).getPath().substring("nether_megastructure/layout/".length());
			var a=new NetherMegaArchitecture.Spec(set,set,module,mask,0,0,"default",3).withFoundation(NetherMegaPlanner.base("pillars_7/pillars_7"));
			var slots=NetherMegaRooms.slots(module); var rotation=NetherMegaStructure.rotationForMask(mask,null);
			var baseline=NetherMegaAssembly.template(NetherRoomExpansionChecks::template,new NetherMegaAssembly.Spec(a,0,List.of()));
			Map<BlockPos,StructureTemplate.StructureBlockInfo> original=new HashMap<>(); NetherMegaSupports.blocks(baseline,true).forEach(b -> original.put(b.pos(),b));
			for(int i=0;i<slots.size();i++) for(int v=1;v<=2;v++) {
				var spec=new NetherMegaAssembly.Spec(a,1<<i,List.of(),0,v<<(i*2),0); var slot=slots.get(i);
				var result=NetherMegaAssembly.template(NetherRoomExpansionChecks::template,spec);
				var plan=NetherMegaRoomTowers.plan(template(NetherMegaRooms.design("tower_"+v)),slot,original,rotation);
				var blocks=ArchitectureChecks.blocks(result);
				expect(spec.solidRooms()==1<<i,"tower room foundation reservation");
				expect(blocks.keySet().stream().allMatch(p -> p.getX()>=0 && p.getX()<48 && p.getZ()>=0 && p.getZ()<48 && p.getY()<50),"tower escaped module");
				for(var b : plan.source().values()) {
					var p=NetherMegaStructure.rotateCellOrigin(b.pos().offset(slot.x(),2,slot.z()),rotation);
					if(!b.state().isAir() && (b.pos().getY()>2 || NetherMegaRoomTowers.protectedDetail(plan.source(),b)))
						expect(b.state().rotate(rotation).equals(blocks.get(p)),"stairs or upper tower changed: "+set+"/"+mask+"/"+i+"/"+v+" at "+p);
				}
				checkRoutes(blocks,original,slot,plan,rotation);
				if(set.startsWith("closed_")) for(var port:plan.ports()) {
					var doorway=template(ResourceLocation.fromNamespaceAndPath("overcharged","nether_megastructure/decor/doorway_"+(set.equals("closed_1") ? "tall" : "small")+"_2"));
					var facing=NetherMegaStructure.rotationForPorts(1,1<<Arrays.asList(NetherMegaPlanner.SIDES).indexOf(port.side()));
					for(var b:NetherMegaSupports.solidBlocks(doorway)) {
						int lane=port.start()+(port.side()==net.minecraft.core.Direction.EAST || port.side()==net.minecraft.core.Direction.NORTH ? b.pos().getX() : 5-b.pos().getX());
						var p=NetherMegaStructure.rotateCellOrigin(NetherMegaRoomTowers.face(slot,port.side(),lane,1).atY(b.pos().getY()+1),rotation);
						expect(b.state().rotate(facing).rotate(rotation).equals(blocks.get(p)),"tower tunnel damaged doorway frame");
					}
				}
				var generated=NetherMegaSupports.blocks(result,true).stream().filter(b -> b.nbt()!=null && b.nbt().getString("id").equals("overcharged:nether_piston")).toList();
				expect(generated.size()==1 && generated.get(0).nbt().getLong("FiredAt")==-1,"generated tower imported author's piston cooldown");
				var tile=new NetherMegaPlanner.Tile(mask,false,46,null,"default",NetherMegaBiomes.Family.SMALL);
				var placedLoot=NetherMegaLoot.plan(42,0,0,tile,loot,spec,NetherRoomExpansionChecks::template);
				expect(placedLoot.chests().size()==2,"tower roof lacks two safe chest spots: "+set+"/"+mask+"/"+i+"/"+v);
				for(var chest : placedLoot.chests()) expect(chest.pos().getY()==48,"tower chest is not on top: "+chest.pos());
				chests+=placedLoot.chests().size();
				if(set.equals("open_1") && v==1) for(int floorY : new int[]{46,58}) {
					var base=NetherMegaFoundationGeometry.template(NetherMegaSupports.encode(List.of(),floorY),template(NetherMegaPlanner.base("pillars_7/pillars_7")),spec,floorY,template(NetherMegaFoundationGeometry.SMALL));
					var foundation=ArchitectureChecks.blocks(base);
					for(int x=0;x<17;x++) for(int z=0;z<17;z++) for(int y=0;y<floorY;y++) {
						BlockPos p=NetherMegaStructure.rotateCellOrigin(new BlockPos(slot.x()+x,y,slot.z()+z),rotation);
						expect(foundation.get(p).is(Blocks.NETHER_BRICKS),"solid_small gap or wrong rotation");
					}
				}
				cases++;
			}
		}
		System.out.println("PASS: "+cases+" procedural tower/style/slot/rotation cases, "+chests+" roof-only chests, intact stairs, 17-square pads, working piston tags and solid_small.");
	}
	private static void solids() throws Exception {
		var full=load(NetherMegaSolids.FULL); int second=0;
		for(int i=0;i<10000;i++) if(NetherMegaSolids.choosePattern(42,i,-i)==2) second++;
		expect(second>4800 && second<5200,"solid pattern variants are not 50/50");
		for(int variant=1;variant<=2;variant++) for(int mask=1;mask<16;mask++) {
			var pattern=load(NetherMegaSolids.pattern(variant)); int padding=pattern.getSize().getZ()-1;
			var composed=NetherMegaSolids.template(full,pattern,mask);
			var spec=new NetherMegaSupports.Spec(15,null,58,true,mask,false).withPattern(variant);
			expect(spec.equals(NetherMegaSupports.Spec.load(spec.save())),"saved solid pattern changed");
			var fitted=NetherMegaSupports.buildTemplate(load(NetherMegaStructure.PLATFORM),composed,spec);
			var blocks=placed(fitted,new BlockPos(-padding,0,-padding),new StructurePlaceSettings());
			// No part of either relief can cut the second layer of the core.
			for(int x=1;x<47;x++) for(int z=1;z<47;z++) expect(blocks.get(new BlockPos(x,30,z)).is(Blocks.NETHER_BRICKS),"pattern buried more than one block");
			for(int side=0;side<4;side++) {
				Rotation r=NetherMegaStructure.rotationForPorts(1,1<<side);
				if((mask & 1<<side)!=0) for(int along=0;along<48;along++) for(int y=0;y<58;y++)
					expect(blocks.get(NetherMegaStructure.rotateCellOrigin(new BlockPos(along,y,0),r)).is(Blocks.NETHER_BRICKS),"shared solid seam gap");
				else {
					var authored=ArchitectureChecks.blocks(pattern);
					for(int along=3;along<45;along++) for(int depth=0;depth<=padding;depth++) for(int y=0;y<47;y++) {
						var expected=(variant==2 ? authored.getOrDefault(new BlockPos(47-along,y,2-depth),Blocks.AIR.defaultBlockState()).rotate(Rotation.CLOCKWISE_180)
							: authored.getOrDefault(new BlockPos(along,y,depth),Blocks.AIR.defaultBlockState())).rotate(r);
						var p=NetherMegaStructure.rotateCellOrigin(new BlockPos(along,y+13,depth-padding),r);
						if(depth==padding && p.getY()>=58) expected=Blocks.AIR.defaultBlockState();
						expect(expected.equals(blocks.getOrDefault(p,Blocks.AIR.defaultBlockState())),"pattern orientation/depth mismatch");
					}
				}
			}
			for(int side : new int[]{1,2}) {
				var strip=NetherMegaSolids.overflow(fitted,side); var origin=side==1 ? new BlockPos(48,0,0) : new BlockPos(0,0,48);
				var actual=placed(strip,origin,new StructurePlaceSettings()); Map<BlockPos,BlockState> expected=new HashMap<>();
				blocks.forEach((p,s) -> { if(side==1 ? p.getX()>=48 : p.getZ()>=48) expected.put(p,s); });
				expect(actual.equals(expected),"one/two-block overflow proxy mismatch");
				checkClipping(strip,origin,Rotation.NONE,BlockPos.ZERO,actual);
			}
		}
		System.out.println("PASS: both solid patterns / 15 masks / four rotations, one-block burial, closed seams, receiving-sector overflow, pattern_2="+second+"/10000.");
	}
	private static void multipleRooms() {
		int cases=0;
		for(String set:List.of("open_1","open_2","closed_1","closed_2","ribcage","alley")) for(int mask=1;mask<16;mask++) {
			String module=NetherMegaStructure.templateForMask(mask,false).getPath().substring("nether_megastructure/layout/".length());
			var slots=NetherMegaRooms.slots(module); if(slots.size()<2) continue;
			var a=new NetherMegaArchitecture.Spec(set,set,module,mask,0,0,"default",3).withFoundation(NetherMegaPlanner.base("pillars_7/pillars_7"));
			var rotation=NetherMegaStructure.rotationForMask(mask,null); int last=slots.size()-1;
			Map<BlockPos,StructureTemplate.StructureBlockInfo> original=new HashMap<>();
			NetherMegaSupports.blocks(NetherMegaAssembly.template(NetherRoomExpansionChecks::template,new NetherMegaAssembly.Spec(a,0,List.of())),true).forEach(b -> original.put(b.pos(),b));
			for(boolean both:new boolean[]{true,false}) {
				var spec=new NetherMegaAssembly.Spec(a,1 | 1<<last,List.of(),0,(both ? 1 : 0) | 2<<(last*2),0);
				var geometry=NetherMegaAssembly.template(NetherRoomExpansionChecks::template,spec); var blocks=ArchitectureChecks.blocks(geometry);
				int pistons=0;
				for(var b:NetherMegaSupports.blocks(geometry,true)) if(b.nbt()!=null && b.nbt().getString("id").equals("overcharged:nether_piston")) { pistons++; expect(b.nbt().getLong("FiredAt")==-1,"multi-room piston cooldown"); }
				expect(pistons==(both ? 2 : 1),"one room removed the other tower piston");
				for(int index:new int[]{0,last}) {
					if(index==0 && !both) continue;
					var slot=slots.get(index); var tower=template(NetherMegaRooms.design("tower_"+(index==0 ? 1 : 2)));
					var plan=NetherMegaRoomTowers.plan(tower,slot,original,rotation);
					for(var b:plan.source().values()) if(!b.state().isAir() && (b.pos().getY()>2 || NetherMegaRoomTowers.protectedDetail(plan.source(),b)))
						expect(b.state().rotate(rotation).equals(blocks.get(NetherMegaStructure.rotateCellOrigin(b.pos().offset(slot.x(),2,slot.z()),rotation))),"other room cut tower stairs/roof");
				}
				cases++;
			}
		}
		System.out.println("PASS: "+cases+" paired tower/tower and ordinary-room/tower compositions preserve stairs, roofs and pistons.");
	}
	private static void checkRoutes(Map<BlockPos,BlockState> blocks,Map<BlockPos,StructureTemplate.StructureBlockInfo> original,NetherMegaRooms.Slot slot,NetherMegaRoomTowers.Plan plan,Rotation rotation) {
		Set<BlockPos> allowed=new HashSet<>();
		for(int x=slot.x();x<slot.x()+17;x++) for(int z=slot.z();z<slot.z()+17;z++) allowed.add(NetherMegaStructure.rotateCellOrigin(new BlockPos(x,0,z),rotation));
		for(var port:plan.ports()) {
			for(int lane=port.start();lane<port.start()+6;lane++) for(int out=1;out<=3;out++) allowed.add(NetherMegaStructure.rotateCellOrigin(NetherMegaRoomTowers.face(slot,port.side(),lane,out),rotation));
			for(int lane=port.start()+1;lane<=port.start()+4;lane++) for(int out=0;out<=3;out++) for(int y=2;y<=4;y++) {
				var p=NetherMegaStructure.rotateCellOrigin(NetherMegaRoomTowers.face(slot,port.side(),lane,out).atY(y),rotation);
				expect(blocks.getOrDefault(p,Blocks.AIR.defaultBlockState()).isAir(),"procedural entry plugged "+slot+" "+port+" "+p);
			}
			var start=NetherMegaStructure.rotateCellOrigin(NetherMegaRoomTowers.face(slot,port.side(),port.center(),3).atY(2),rotation);
			Set<BlockPos> seen=new HashSet<>(); ArrayDeque<BlockPos> q=new ArrayDeque<>(); q.add(start);
			while(!q.isEmpty()) {
				var p=q.remove(); if(!seen.add(p)) continue;
				for(var d:NetherMegaPlanner.SIDES) { var next=p.relative(d);
					if(!seen.contains(next) && next.getX()>=0 && next.getX()<48 && next.getZ()>=0 && next.getZ()<48
						&& !blocks.getOrDefault(next.below(),Blocks.AIR.defaultBlockState()).isAir()
						&& blocks.getOrDefault(next,Blocks.AIR.defaultBlockState()).isAir() && blocks.getOrDefault(next.above(),Blocks.AIR.defaultBlockState()).isAir()) q.add(next);
				}
			}
			boolean reached=false;
			for(int x=5;x<12;x++) for(int z=5;z<12;z++) { var p=new BlockPos(x,0,z); var b=plan.source().get(p);
				if((b==null || b.state().isAir()) && seen.contains(NetherMegaStructure.rotateCellOrigin(p.offset(slot.x(),2,slot.z()),rotation))) reached=true; }
			expect(reached,"door fails to reach tower chamber: "+slot+" "+port+" "+rotation+" visited="+seen.size());
		}
		blocks.forEach((p,s) -> { if(p.getY()<2 && !s.isAir() && !allowed.contains(p.atY(0)))
			expect(original.containsKey(p) && !original.get(p).state().isAir(),"extra 19x19 pad at "+p); });
	}
	private static void clusters() throws Exception {
		var config=BiomeChecks.config(); int pairs=0,edges=0;
		for(long seed:new long[]{1,42}) {
			var planner=new NetherMegaPlanner(seed,config); var reverse=new NetherMegaPlanner(seed,config);
			List<NetherMegaPlanner.Cell> platforms=new ArrayList<>();
			for(int x=-32;x<32;x++) for(int z=-32;z<32;z++) { var t=planner.tile(x,z); if(t!=null && t.platform()) platforms.add(new NetherMegaPlanner.Cell(x,z)); }
			for(var c:platforms) {
				int pattern=planner.solidPattern(c.x(),c.z());
				for(var d:NetherMegaPlanner.SIDES) { var n=c.neighbour(d); var t=planner.tile(n.x(),n.z());
					if(t!=null && t.platform() && t.floorY()==planner.tile(c.x(),c.z()).floorY()) {
						expect(pattern==planner.solidPattern(n.x(),n.z()),"cluster changed solid pattern"); pairs++;
						if(Math.floorDiv(c.x(),3)!=Math.floorDiv(n.x(),3) || Math.floorDiv(c.z(),3)!=Math.floorDiv(n.z(),3)) edges++;
					}
				}
			}
			Collections.reverse(platforms); for(var c:platforms) expect(planner.solidPattern(c.x(),c.z())==reverse.solidPattern(c.x(),c.z()),"cluster pattern depends on generation order");
		}
		expect(pairs>100 && edges>10,"insufficient cluster test sample");
		System.out.println("PASS: coherent platform patterns over "+pairs+" neighbor pairs, "+edges+" sector-boundary pairs and reverse generation order.");
	}
	private static BlockState uncracked(BlockState s) { return s.is(Blocks.CRACKED_NETHER_BRICKS) ? Blocks.NETHER_BRICKS.defaultBlockState() : s; }
	private static void reference() throws Exception {
		StructureTemplate ref=new StructureTemplate();
		try(var stream=NetherRoomExpansionChecks.class.getResourceAsStream("/references/tower_dead_end.nbt")) {
			var tag=NbtIo.readCompressed(stream,NbtAccounter.unlimitedHeap()); var palette=tag.getList("palette",10);
			for(int i=0;i<palette.size();i++) if(palette.getCompound(i).getString("Name").equals("overcharged:nether_piston")) palette.getCompound(i).putString("Name","minecraft:beacon");
			ref.load(BuiltInRegistries.BLOCK.asLookup(),tag);
		}
		var expected=ArchitectureChecks.blocks(ref); int matched=0;
		for(String set:List.of("open_1","open_2","closed_1","closed_2","ribcage","alley")) {
			var a=new NetherMegaArchitecture.Spec(set,set,"dead_end_small",1,0,0,"default",3);
			var spec=new NetherMegaAssembly.Spec(a,1,List.of(),0,1,0);
			var actual=ArchitectureChecks.blocks(NetherMegaAssembly.template(NetherRoomExpansionChecks::template,spec));
			var slot=NetherMegaRooms.slots(a.module()).get(0);
			for(int x=0;x<17;x++) for(int z=0;z<17;z++) for(int y=0;y<3;y++) {
				var e=uncracked(expected.getOrDefault(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState()));
				var got=uncracked(actual.getOrDefault(new BlockPos(slot.x()+x,y+2,slot.z()+z),Blocks.AIR.defaultBlockState()));
				expect(e.equals(got),"reference vestibule mismatch "+set+" at "+x+","+y+","+z+": "+got+" expected "+e); matched++;
			}
		}
		System.out.println("PASS: user's dead-end reference matched at all "+matched+" entrance-layer voxels across six architecture sets (cracks ignored).");
	}
}
