package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import java.util.*;
import static name.modid.WorldGenerationChecks.*;

final class LootRemnantChecks {
	private static void revisedLoot(NetherMegaConfig config) throws Exception {
		var settings = config.loot(); int ordinaryRoom = 0, deadRoom = 0, closedFirst = 0, closedSecond = 0;
		var bridge = new NetherMegaPlanner.Tile(5,false,46,null,"default",NetherMegaBiomes.Family.SMALL);
		var dead = new NetherMegaPlanner.Tile(1,false,46,null,"default",NetherMegaBiomes.Family.SMALL);
		var closed = new NetherMegaArchitecture.Spec("closed_2","closed_2","bridge_small",5,0,0,"default",0);
		for (int seed = 0; seed < 100000; seed++) {
			int n = NetherMegaLoot.count(seed,0,0,bridge,settings,closed); if (n > 0) closedFirst++; if (n == 2) closedSecond++;
			int room = NetherMegaLoot.roomCount(seed,0,0,0,settings);
			if (Math.min(2,room + NetherMegaLoot.count(seed,0,0,bridge,settings)) > 0) ordinaryRoom++;
			if (Math.min(2,room + NetherMegaLoot.count(seed,0,0,dead,settings)) > 0) deadRoom++;
		}
		expect(Math.abs(closedFirst/100000.0-.06)<.003 && Math.abs(closedSecond/(double)closedFirst-.06)<.015,"closed loot 6%/6%");
		expect(Math.abs(ordinaryRoom/100000.0-.321)<.005 && Math.abs(deadRoom/100000.0-.51)<.005,"independent room/dead-end rolls");
		var roomOnly = new NetherMegaLoot.Settings(0,0,0,0,0,0,1,1,0);
		var all = new NetherMegaLoot.Settings(1,1,1,1,1,1,1,1,1);
		for (int mask : new int[]{1,3,6,9,12,15}) for (String set : List.of("open_1","open_2","closed_1","closed_2","ribcage","alley")) {
			String module = NetherMegaStructure.templateForMask(mask,false).getPath().replace("nether_megastructure/layout/","");
			var a = new NetherMegaArchitecture.Spec(set,set,module,mask,0,0,"default",0);
			var assembly = new NetherMegaAssembly.Spec(a,1,List.of());
			var tile = new NetherMegaPlanner.Tile(mask,false,46,null,"default",NetherMegaBiomes.Family.SMALL);
			var loot = NetherMegaLoot.plan(123,0,0,tile,roomOnly,assembly,AssemblyChecks::template);
			expect(loot.chests().size() == 2,"room-only rolls cannot find two wall spots " + set + "/" + mask);
			var slot = NetherMegaRooms.slots(module).get(0); var rotation = NetherMegaStructure.rotationForMask(mask,null);
			Set<BlockPos> area = new HashSet<>(); for (int x=slot.x();x<slot.x()+17;x++) for (int z=slot.z();z<slot.z()+17;z++) area.add(NetherMegaStructure.rotateCellOrigin(new BlockPos(x,0,z),rotation));
			expect(loot.chests().stream().allMatch(c -> area.contains(c.pos().atY(0))),"room roll placed chest in corridor");
			expect(NetherMegaLoot.plan(123,0,0,tile,all,assembly,AssemblyChecks::template).chests().size() == 2,"combined room and module rolls exceeded cap");
		}
		var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("overcharged","nether_megastructure/architecture/bridge_small/thick_columns");
		var source = load(id); int thick = 0;
		for (int seed=0;seed<10000;seed++) if (NetherMegaLoot.thick(source,seed,.8) != null) thick++;
		expect(Math.abs(thick/10000.0-.8)<.02,"thick column chest rate");
		for (var rotation : net.minecraft.world.level.block.Rotation.values()) {
			var decor = new NetherMegaDecor.Placement(id,NetherMegaStructure.rotateCellOrigin(new BlockPos(21,1,0),rotation),rotation,new NetherMegaDecor.Variant("thick_columns_holes",42));
			var tile = new NetherMegaPlanner.Tile(rotation == net.minecraft.world.level.block.Rotation.NONE || rotation == net.minecraft.world.level.block.Rotation.CLOCKWISE_180 ? 5 : 10,false,46,null,"old_city",NetherMegaBiomes.Family.SMALL);
			var loot = NetherMegaLoot.plan(42,0,0,tile,all,null,List.of(decor),AssemblyChecks::template);
			expect(loot.chests().size() == 1,"thick must replace exactly one roof block");
			var template = NetherMegaDecorGeometry.template(source,decor.variant());
			var actual = placed(template,decor.localOrigin().above(),new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setRotation(rotation));
			var p = loot.chests().get(0).pos();
			expect(actual.containsKey(p) && actual.containsKey(p.below()) && !actual.containsKey(p.above()) && p.getY()==20,"thick chest not in authored top layer");
		}
		System.out.println("PASS: closed="+closedFirst+"/100000 second="+closedSecond+", ordinary+room="+ordinaryRoom+", dead+room="+deadRoom+", thick="+thick+"/10000; room scope and shared two-chest cap.");
	}
	static void run() throws Exception {
		var config = BiomeChecks.config();
		expect(config.loot().equals(NetherMegaLoot.Settings.DEFAULT) && config.remnants().equals(NetherMegaRemnants.Settings.DEFAULT), "new settings must roundtrip shipped JSON");
		for (int mask : new int[]{1, 5, 9, 11, 15}) {
			var t = new NetherMegaPlanner.Tile(mask, false, 46, null, "default", NetherMegaBiomes.Family.SMALL);
			int first = 0, second = 0, trials = 200000;
			for (int n = 0; n < trials; n++) { int count = NetherMegaLoot.count(n, n % 71, -n % 59, t, config.loot());
				if (count > 0) first++; if (count == 2) second++; expect(count <= 2, "too many chests"); }
			double chance = mask == 1 ? .30 : .03;
			expect(Math.abs(first / (double) trials - chance) < .004, "first chest probability");
			expect(Math.abs(second / (double) first - chance) < .01, "conditional second chest probability");
			System.out.println("Loot mask=" + mask + ": first=" + first + "/" + trials + ", second=" + second + "/" + first);
			for (String biome : List.of("pathways", "pipes", "old_city")) expect(NetherMegaLoot.count(1, 0, 0,
				new NetherMegaPlanner.Tile(mask, false, 46, null, biome, NetherMegaBiomes.Family.SMALL), new NetherMegaLoot.Settings(1,1,1,1)) == 0, "loot escaped default");
			expect(NetherMegaLoot.count(1, 0, 0, t.asPlatform(), new NetherMegaLoot.Settings(1,1,1,1)) == 0, "loot on platform");
		}
		int chestCases = 0;
		for (int mask = 1; mask < 16; mask++) for (String set : List.of("open_1", "open_2", "closed_1", "closed_2", "alley", "ribcage")) for (boolean ruined : new boolean[]{false, true}) {
			String module = NetherMegaStructure.templateForMask(mask, false).getPath().replace("nether_megastructure/layout/", "");
			var a = new NetherMegaArchitecture.Spec(set, set, module, mask, 0, 0, "default", 0, 0, 0, 123,
				ruined, ruined, .7, 123, 15, "nether_megastructure/base/pillars_8/pillars_8");
			var assembly = new NetherMegaAssembly.Spec(a, (1 << NetherMegaRooms.slots(module).size()) - 1, List.of());
			var geometry = NetherMegaAssembly.template(AssemblyChecks::template, assembly);
			var occupied = ArchitectureChecks.blocks(geometry);
			occupied.values().removeIf(s -> s.isAir());
			var loot = NetherMegaLoot.place(geometry, 2, 123, 2);
			expect(loot.chests().size() == 2, "no safe chest spaces " + set + "/" + mask);
			expect(loot.equals(NetherMegaLoot.Spec.load(loot.save())), "loot serialization");
			for (var chest : loot.chests()) {
				BlockPos p = chest.pos(); expect(!occupied.containsKey(p) && !occupied.containsKey(p.above()), "chest or lid intersects architecture");
				expect(occupied.containsKey(p.below()), "chest over a ruin hole");
				expect(occupied.containsKey(p.relative(chest.facing().getOpposite())), "chest has no wall behind it");
				expect(!occupied.containsKey(p.relative(chest.facing())), "chest front obstructed");
			}
			for (var b : NetherMegaSupports.solidBlocks(NetherMegaLoot.template(loot))) {
				expect(b.state().is(Blocks.CHEST) && b.nbt() != null && b.nbt().getString("LootTable").equals(NetherMegaLoot.TABLE), "End City loot NBT missing");
			}
			chestCases++;
		}
		int remnantCases = 0;
		for (Direction low : SIDES) for (int height : new int[]{46,58}) {
			var t = new NetherMegaPlanner.Tile(bit(low) | bit(low.getOpposite()),false,height,low,"default",NetherMegaBiomes.Family.SMALL);
			var loot = NetherMegaLoot.plan(1,0,0,t,new NetherMegaLoot.Settings(1,1,1,1),null,AssemblyChecks::template);
			expect(loot.chests().size() == 2, "stairs must allow loot in every rotation");
		}
		for (String family : List.of("pillars_3", "pillars_7", "pillars_8", "pillars_9")) for (int top : new int[]{29, 33, 37}) {
			var id = NetherMegaPlanner.base(family + "/" + family);
			var spec = new NetherMegaRemnants.Spec(id, 42, top, 2, -3);
			expect(spec.equals(NetherMegaRemnants.Spec.load(spec.save())), "remnant serialization");
			var blocks = ArchitectureChecks.blocks(NetherMegaRemnants.template(load(id), spec));
			expect(blocks.keySet().stream().anyMatch(p -> p.getY() > 25), "remnant drowned in lava");
			expect(blocks.keySet().stream().allMatch(p -> p.getY() <= top && p.getX() >= 0 && p.getX() < 48 && p.getZ() >= 0 && p.getZ() < 48), "remnant has layout or escaped cell");
			Set<BlockPos> connected = new HashSet<>(); ArrayDeque<BlockPos> q = new ArrayDeque<>();
			blocks.keySet().stream().filter(p -> p.getY() == 0).forEach(q::add);
			while (!q.isEmpty()) { var p = q.remove(); if (!connected.add(p)) continue; for (Direction d : Direction.values()) if (blocks.containsKey(p.relative(d)) && !connected.contains(p.relative(d))) q.add(p.relative(d)); }
			expect(connected.containsAll(blocks.keySet()), "floating remnant chips"); remnantCases++;
		}
		var planner = NetherMegaPlanner.get(1, config); int remnants = 0;
		for (int z = -24; z <= 24; z++) for (int x = -24; x <= 24; x++) {
			var remnant = NetherMegaRemnants.plan(1, planner, config, x, z); if (remnant == null) continue;
			expect(planner.tile(x, z) == null, "remnant overwrote an occupied cell");
			boolean owner = false; var cell = new NetherMegaPlanner.Cell(x, z);
			for (Direction d : SIDES) { var n = cell.neighbour(d); var a = planner.architecture(n.x(), n.z());
				owner |= a != null && a.zoneRuined() && planner.sameBiomeInstance(cell, n) && a.districtX() == remnant.zoneX() && a.districtZ() == remnant.zoneZ(); }
			expect(owner, "remnant outside ruined zone"); remnants++;
		}
		expect(remnants > 0, "no remnants generated");
		for (var t : List.of(EntityType.ZOMBIFIED_PIGLIN, EntityType.PIGLIN, EntityType.GHAST, EntityType.MAGMA_CUBE, EntityType.SKELETON)) expect(NetherMobSpawns.disabled(t), "requested mob not disabled");
		revisedLoot(config);
		for (var t : List.of(EntityType.PIGLIN_BRUTE, EntityType.BLAZE, EntityType.ENDERMAN, EntityType.WITHER_SKELETON)) expect(!NetherMobSpawns.disabled(t), "unrequested mob disabled");
		System.out.println("PASS: " + chestCases + " safe loot geometries, " + remnantCases + " remnant shapes, " + remnants + " actual empty-slot remnants, mob exclusions.");
	}
}
