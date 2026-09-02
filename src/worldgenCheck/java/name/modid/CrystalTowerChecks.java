package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import java.util.*;
import static name.modid.WorldGenerationChecks.expect;

/** Headless checks: real authored NBT, rotations, saved decisions, loot scopes
 * and nearest-neighbour distances. No client, screenshots or world writes. */
final class CrystalTowerChecks {
	static void run() throws Exception {
		geometry(); spacing();
	}
	private static StructureTemplate tower() throws Exception {
		try (var input = CrystalTowerChecks.class.getResourceAsStream("/data/overcharged/structure/"+NetherMegaCrystalTowers.TEMPLATE.getPath()+".nbt")) {
			expect(input != null,"missing tower NBT");
			CompoundTag nbt = NbtIo.readCompressed(input,NbtAccounter.unlimitedHeap());
			int crystalIndex = -1; ListTag palette = nbt.getList("palette",10);
			for (int i = 0; i < palette.size(); i++) if (palette.getCompound(i).getString("Name").equals("overcharged:nether_crystal")) {
				crystalIndex = i;
				// This standalone vanilla bootstrap does not run Fabric initializers.
				// Use a vanilla BE-bearing surrogate ONLY in this test's private copy;
				// the production template and custom BE NBT remain untouched.
				palette.getCompound(i).putString("Name","minecraft:beacon");
			}
			expect(crystalIndex >= 0,"tower missing nether crystal palette entry");
			int crystals = 0; ListTag entries = nbt.getList("blocks",10);
			for (int i = 0; i < entries.size(); i++) {
				var b = entries.getCompound(i); if (b.getInt("state") != crystalIndex) continue;
				var p = b.getList("pos",3);
				expect(p.getInt(0)==5 && p.getInt(1)==5 && p.getInt(2)==6,"authored crystal anchor changed");
				expect(b.getCompound("nbt").getString("id").equals("overcharged:nether_crystal"),"missing crystal block entity"); crystals++;
			}
			expect(crystals==1,"tower must contain exactly one crystal");
			StructureTemplate result = new StructureTemplate(); result.load(BuiltInRegistries.BLOCK.asLookup(),nbt); return result;
		}
	}
	private static void geometry() throws Exception {
		StructureTemplate tower = tower(); int cases = 0, lootOutside = 0;
		java.util.function.Function<ResourceLocation,StructureTemplate> loader = id -> id.equals(NetherMegaCrystalTowers.TEMPLATE) ? tower : AssemblyChecks.template(id);
		var lootRules = new NetherMegaLoot.Settings(1,1,1,1,1,1,1,1,1);
		for (String set : List.of("open_1","open_2","closed_1","closed_2","ribcage","alley")) for (int mask = 1; mask < 16; mask++) {
			String module = NetherMegaStructure.templateForMask(mask,false).getPath().substring("nether_megastructure/layout/".length());
			var a = new NetherMegaArchitecture.Spec(set,set,module,mask,0,0,"default",3).withFoundation(NetherMegaPlanner.base("pillars_3/pillars_3"));
			var slots = NetherMegaRooms.slots(module); var rotation = NetherMegaStructure.rotationForMask(mask,null);
			for (int i = 0; i < slots.size(); i++) {
				var slot = slots.get(i);
				var spec = new NetherMegaAssembly.Spec(a,(1<<slots.size())-1,List.of(),1<<i);
				var original = NetherMegaAssembly.template(loader,new NetherMegaAssembly.Spec(a,spec.rooms(),List.of()));
				if (!NetherMegaCrystalTowers.eligible(a)) {
					expect(spec.towerRooms()==0,"roofed/decorated room retained a tower reservation");
					expect(ArchitectureChecks.blocks(original).equals(ArchitectureChecks.blocks(NetherMegaAssembly.template(loader,spec))),"rejected tower altered architecture");
					continue;
				}
				expect(spec.equals(NetherMegaAssembly.Spec.load(spec.save())),"tower room save roundtrip");
				var legacy = spec.save(); legacy.remove("TowerRooms"); legacy.putInt("Version",1);
				expect(NetherMegaAssembly.Spec.load(legacy).towerRooms()==0,"legacy assembly unexpectedly adds a tower");
				var result = NetherMegaAssembly.template(loader,spec);
				var blocks = ArchitectureChecks.blocks(result); blocks.values().removeIf(state -> state.isAir());
				for (var old : NetherMegaSupports.solidBlocks(original))
					expect(old.state().equals(blocks.get(old.pos())),"tower removed/replaced existing architecture");
				Set<BlockPos> authored = new HashSet<>();
				var facing = NetherMegaCrystalTowers.entranceRotation(slot);
				for (var b : NetherMegaSupports.solidBlocks(tower)) {
					BlockPos relative = StructureTemplate.transform(b.pos().offset(-5,2,-6),Mirror.NONE,facing,BlockPos.ZERO);
					BlockPos p = NetherMegaStructure.rotateCellOrigin(relative.offset(slot.x()+8,0,slot.z()+8),rotation);
					authored.add(p); expect(b.state().rotate(facing).rotate(rotation).equals(blocks.get(p)),"tower overwritten or incorrectly rotated: "+set+"/"+mask+"/"+i);
					if (b.pos().getY()==0 && b.state().getBlock() instanceof StairBlock)
						expect(blocks.get(p).getValue(StairBlock.FACING)==rotation.rotate(slot.entrance().getOpposite()),"tower stairs face away from room entry");
				}
				expect(NetherMegaSupports.solidBlocks(result).stream().filter(b -> b.nbt()!=null && b.nbt().getString("id").equals("overcharged:nether_crystal")).count()==1,"crystal BE NBT lost in assembly");
				Set<BlockPos> interior = new HashSet<>();
				for (int x = slot.x(); x < slot.x()+17; x++) for (int z = slot.z(); z < slot.z()+17; z++) {
					BlockPos p = NetherMegaStructure.rotateCellOrigin(new BlockPos(x,0,z),rotation); interior.add(p);
					expect(blocks.containsKey(p.above()),"tower room floor missing");
				}
				var before=ArchitectureChecks.blocks(original);
				for (BlockPos p : blocks.keySet()) if (p.getY() >= 2 && interior.contains(p.atY(0)))
					expect(authored.contains(p) || blocks.get(p).equals(before.get(p)),"crystal changed unrelated room architecture");
				for (int lane = 2; lane <= 3; lane++) for (int y = 2; y <= 4; y++) {
					BlockPos p = NetherMegaStructure.rotateCellOrigin(slot.door(lane,y,0),rotation);
					expect(!blocks.containsKey(p),"tower room entry obstructed");
				}
				for (int floorY : new int[]{46,58}) {
					var tile = new NetherMegaPlanner.Tile(mask,false,floorY,null,"default",NetherMegaBiomes.Family.SMALL);
					var loot = NetherMegaLoot.plan(42,0,0,tile,lootRules,spec,loader);
					for (var chest : loot.chests()) expect(!interior.contains(chest.pos().atY(0)),"chest generated inside exclusive tower room");
					lootOutside += loot.chests().size();
				}
				if (set.equals("open_1") && i==0) {
					for (String family : List.of("pillars_3","pillars_7","pillars_8")) for (int floorY : new int[]{46,58}) {
						var foundationId = NetherMegaPlanner.base(family+"/"+family);
						var supported = new NetherMegaAssembly.Spec(a.withFoundation(foundationId),spec.rooms(),List.of(),1<<i);
						var base = NetherMegaFoundationGeometry.template(NetherMegaSupports.encode(List.of(),floorY),loader.apply(foundationId),supported,floorY);
						var foundation = ArchitectureChecks.blocks(base);
						for (BlockPos contact : NetherMegaFoundationGeometry.roomContacts(supported)) {
							expect(foundation.containsKey(contact.atY(floorY-1)),"tower room lacks a support cap");
						}
					}
				}
				cases++;
			}
		}
		expect(lootOutside > 0,"tower wrongly suppresses all module loot");
		var ruinedZone = new NetherMegaArchitecture.Spec("open_1","open_1","dead_end_small",1,0,0,"default",0,0,0,1,true,false,.5,1);
		expect(!NetherMegaCrystalTowers.eligible(ruinedZone),"intact module in ruined district must reject towers");
		expect(NetherMegaDecor.CRYSTAL_TOWER.role()==NetherMegaDecor.Role.MAIN && NetherMegaDecor.CRYSTAL_TOWER.exclusiveRoom(),"tower decor definition");
		expect(NetherMegaDecor.CHEST.role()==NetherMegaDecor.Role.SUBORDINATE && !NetherMegaDecor.CHEST.exclusiveRoom(),"chest decor definition");
		System.out.println("PASS: "+cases+" tower room/style/rotation cases, authored blocks + crystal BE, clear entrances, roofs, exclusive loot and legacy saves.");
	}
	private static void spacing() throws Exception {
		var config = BiomeChecks.config();
		expect(config.decor().crystalTowers().equals(NetherMegaCrystalTowers.Settings.DEFAULT),"shipped tower settings");
		List<Double> nearest = new ArrayList<>(); int total = 0;
		for (long seed : new long[]{1,42}) {
			var planner = new NetherMegaPlanner(seed,config); var towers = new NetherMegaCrystalTowers(seed,config,planner);
			Map<NetherMegaPlanner.Cell,NetherMegaCrystalTowers.Site> chosen = new LinkedHashMap<>();
			for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
				var site = towers.selected(x,z); if (site == null) continue;
				chosen.put(new NetherMegaPlanner.Cell(x,z),site);
				var a = planner.architecture(site.cellX(),site.cellZ());
				expect((NetherMegaRooms.select(a,config.rooms()) & 1<<site.slot())!=0,"tower lacks an existing room");
				expect(NetherMegaCrystalTowers.eligible(a),"landmark placed in ruined district or roofed/decorated room");
				expect(towers.rooms(site.cellX(),site.cellZ())==1<<site.slot(),"cell/spacing-grid boundary lost tower");
			}
			expect(chosen.size()>12,"tower planning is too sparse"); total += chosen.size();
			for (var entry : chosen.entrySet()) {
				double distance = chosen.values().stream().filter(s -> s!=entry.getValue()).mapToDouble(s -> NetherMegaCrystalTowers.horizontalDistance(s,entry.getValue())).min().orElseThrow();
				expect(distance>=400,"tower spacing violation, including across floor/negative-coordinate boundaries");
				if (Math.abs(entry.getKey().x())<3 && Math.abs(entry.getKey().z())<3) nearest.add(distance);
			}
			// A fresh cache queried in reverse must produce the identical sites.
			var reverse = new NetherMegaCrystalTowers(seed,config,planner);
			for (int x = 3; x >= -3; x--) for (int z = 3; z >= -3; z--)
				expect(Objects.equals(chosen.get(new NetherMegaPlanner.Cell(x,z)),reverse.selected(x,z)),"tower selection depends on generation order");
		}
		double average = nearest.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
		expect(average>=400 && average<700,"nearest tower average far from requested ~500: "+average);
		System.out.printf(java.util.Locale.ROOT,"PASS: %d towers across two seeds, nearest distance mean %.1f blocks (interior sample), minimum >=400; reverse-order decisions match.%n",total,average);
	}
}
