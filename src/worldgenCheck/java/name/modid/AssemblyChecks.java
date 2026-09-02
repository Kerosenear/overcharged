package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import java.util.*;
import static name.modid.WorldGenerationChecks.*;

final class AssemblyChecks {
	static StructureTemplate template(ResourceLocation id) {
		if (AssemblyChecks.class.getResource("/data/overcharged/structure/" + id.getPath() + ".nbt") == null) return new StructureTemplate();
		try { return load(id); } catch (Exception e) { throw new IllegalStateException(e); }
	}
	static void run() throws Exception {
		expect(NetherMegaSupports.solidBlocks(NetherMegaSupports.encode(List.of(), 2)).isEmpty(), "fully collapsed assembly must allow an empty palette");
		var settings = BiomeChecks.config().rooms(); expect(settings.equals(NetherMegaRooms.Settings.DEFAULT), "shipped room settings");
		int assemblies = 0, entrances = 0;
		for (int mask = 1; mask < 16; mask++) for (String set : List.of("open_1", "open_2", "closed_1", "closed_2", "ribcage", "alley")) {
			String module = NetherMegaStructure.templateForMask(mask, false).getPath().substring("nether_megastructure/layout/".length());
			var a = new NetherMegaArchitecture.Spec(set, set, module, mask, 0, 0, "default", 0);
			var slots = NetherMegaRooms.slots(module); if (slots.isEmpty()) continue;
			Rotation rotation = NetherMegaStructure.rotationForMask(mask, null);
			Set<BlockPos> originalFloor = new HashSet<>();
			ArchitectureChecks.blocks(NetherMegaAssembly.template(AssemblyChecks::template, new NetherMegaAssembly.Spec(a, 0, List.of())))
				.keySet().stream().filter(p -> p.getY() == 0).forEach(originalFloor::add);
			for (int selected = 1; selected < 1 << slots.size(); selected++) {
				var spec = new NetherMegaAssembly.Spec(a, selected, List.of());
				expect(spec.equals(NetherMegaAssembly.Spec.load(spec.save())), "room/assembly save roundtrip");
				var result = NetherMegaAssembly.template(AssemblyChecks::template, spec);
				var blocks = ArchitectureChecks.blocks(result);
				Set<BlockPos> allowedFloor = new HashSet<>(originalFloor);
				for (int i = 0; i < slots.size(); i++) if ((selected & 1 << i) != 0) {
					var slot = slots.get(i);
					for (int x = slot.x(); x < slot.x() + 17; x++) for (int z = slot.z(); z < slot.z() + 17; z++)
						allowedFloor.add(NetherMegaStructure.rotateCellOrigin(new BlockPos(x, 0, z), rotation));
					for (int lane = 0; lane < 6; lane++) for (int depth = -2; depth <= 2; depth++)
						allowedFloor.add(NetherMegaStructure.rotateCellOrigin(slot.door(lane, 0, depth), rotation));
				}
				expect(blocks.keySet().stream().filter(p -> p.getY() == 0).allMatch(allowedFloor::contains), "ordinary room added a 19x19 floor skirt: " + set + "/" + module + "/" + selected);
				if (set.equals("alley")) {
					var trees = NetherMegaTrees.groups(NetherMegaSupports.solidBlocks(result));
					for (var b : NetherMegaSupports.solidBlocks(result)) if (b.state().is(Blocks.NETHER_WART_BLOCK))
						expect(trees.stream().anyMatch(tree -> tree.contains(b.pos())), "room join orphaned an alley canopy: " + module + "/" + mask + "/" + selected);
				}
				expect(blocks.keySet().stream().allMatch(p -> p.getX() >= 0 && p.getX() < 48 && p.getZ() >= 0 && p.getZ() < 48), "room outside cell");
				for (int i = 0; i < slots.size(); i++) if ((selected & 1 << i) != 0) {
					var slot = slots.get(i);
					if (Set.of("closed_1", "closed_2", "ribcage").contains(set)) {
						int roof = set.equals("closed_1") ? 10 : set.equals("closed_2") ? 7 : 6;
						for (int lane = set.equals("ribcage") ? 2 : 0; lane < (set.equals("ribcage") ? 4 : 6); lane++) for (int depth = -3; depth <= 3; depth++)
							expect(blocks.containsKey(NetherMegaStructure.rotateCellOrigin(slot.door(lane, roof, depth), rotation)), "disconnected room/module ceiling");
						if (set.equals("closed_2")) for (int lane = -2; lane <= 7; lane++) for (int depth = -3; depth <= 3; depth++) {
							BlockPos p = NetherMegaStructure.rotateCellOrigin(slot.door(lane, 6, depth), rotation);
							var state = blocks.get(p); if (state == null || !state.is(Blocks.NETHER_BRICK_STAIRS)) continue;
							Direction facing = state.getValue(net.minecraft.world.level.block.StairBlock.FACING);
							expect(blocks.getOrDefault(p.below().relative(facing), Blocks.AIR.defaultBlockState()).is(Blocks.NETHER_BRICKS), "cornice must follow an actual wall");
						}
					}
					for (int x = slot.x(); x < slot.x() + 17; x++) for (int z = slot.z(); z < slot.z() + 17; z++) {
						BlockPos p = NetherMegaStructure.rotateCellOrigin(new BlockPos(x, 0, z), rotation);
						expect(blocks.containsKey(p), "room has an unfloored interior");
					}
					for (int lane = 2; lane <= 3; lane++) for (int depth = -2; depth <= 2; depth++) {
						BlockPos floor = NetherMegaStructure.rotateCellOrigin(slot.door(lane, 0, depth), rotation);
						expect(blocks.containsKey(floor), "room entrance lacks a continuous floor " + spec + " " + floor);
						for (int y = 2; y <= 4; y++) {
							BlockPos p = floor.atY(y); var state = blocks.get(p);
							expect(state == null || state.isAir(), "room entrance obstructed " + set + "/" + module + " mask=" + mask + " slot=" + i + " at " + p + " by " + state);
						}
					}
					entrances++;
				}
				for (Direction side : SIDES) if ((mask & bit(side)) != 0)
					for (int lane = 21; lane <= 26; lane++) for (int y = 0; y < 2; y++) {
						BlockPos p = switch (side) { case NORTH -> new BlockPos(lane,y,0); case SOUTH -> new BlockPos(lane,y,47);
							case EAST -> new BlockPos(47,y,lane); default -> new BlockPos(0,y,lane); };
						expect(blocks.containsKey(p), "room changed an external layout port");
					}
				assemblies++;
			}
		}
		for (String module : List.of("corner_small", "crossroads_small", "dead_end_small", "three_way_crossroads_small")) {
			int first = 0, second = 0, trials = 20000;
			for (int i = 0; i < trials; i++) {
				var a = new NetherMegaArchitecture.Spec("open_1", "open_1", module, 1, 0, 0, "default", 0, i, -i, i);
				int chosen = NetherMegaRooms.select(a, settings), count = Integer.bitCount(chosen);
				expect(count <= 2 && (chosen >>> NetherMegaRooms.slots(module).size()) == 0, "room roll selected duplicate/invalid slots");
				if (count > 0) first++; if (count > 1) second++;
			}
			expect(Math.abs(first / (double) trials - (module.equals("dead_end_small") ? .50 : .05)) < .012, "room first chance " + module);
			if (!module.equals("dead_end_small")) expect(Math.abs(second / (double) first - .05) < .025, "room conditional second chance");
		}
		phantomDoorways(); ruins(); RoomRevisionChecks.run();
		System.out.println("PASS: " + assemblies + " room/module/set/rotation assemblies, " + entrances + " clear entrances, all slot combinations, room probability and saved assembly checks.");
	}
	private static void phantomDoorways() {
		var fake = new NetherMegaDecor.Placement(ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/decor/doorway_tall_1"), new BlockPos(21, 0, 0), Rotation.NONE);
		for (String set : List.of("closed_1", "closed_2")) {
			var a = new NetherMegaArchitecture.Spec(set, set, "bridge_extra_small", 5, 0, 0, "pathways", 0);
			var result = NetherMegaAssembly.template(AssemblyChecks::template, new NetherMegaAssembly.Spec(a, 0, List.of(fake)));
			expect(NetherMegaSupports.solidBlocks(result).size() == 96, "missing narrow architecture created phantom decor");
		}
		var pipes = new NetherMegaArchitecture.Spec("pipes", "pipe", "bridge_extra_small", 5, 0, 0, "pipes", 0);
		expect(NetherMegaSupports.solidBlocks(NetherMegaAssembly.template(AssemblyChecks::template,
			new NetherMegaAssembly.Spec(pipes, 0, List.of(fake)))).size() > 96, "pipes visible architecture missing");
	}
	private static void ruins() {
		int collapsed = 0, doorwayDamage = 0;
		var doorway = new NetherMegaDecor.Placement(ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/decor/doorway_tall_1"), new BlockPos(21, 0, 0), Rotation.NONE);
		for (int seed = 1; seed <= 32; seed++) {
			var a = new NetherMegaArchitecture.Spec("closed_1", "closed_1", "crossroads_small", 15, 0, 0, "default", 0,
				0, 0, seed, true, true, 1, seed, 15, "nether_megastructure/base/pillars_3/pillars_3");
			var spec = new NetherMegaAssembly.Spec(a, 15, List.of(doorway));
			var result = NetherMegaAssembly.template(AssemblyChecks::template, spec);
			Set<BlockPos> solids = new HashSet<>(); for (var b : NetherMegaSupports.solidBlocks(result)) solids.add(b.pos());
			var support = new HashSet<>(NetherMegaRuins.supportFootprint(a)); support.addAll(NetherMegaFoundationGeometry.roomContacts(spec));
			support.removeAll(NetherMegaRuins.contactCuts(a, support));
			Set<BlockPos> unseen = new HashSet<>(solids);
			while (!unseen.isEmpty()) {
				ArrayDeque<BlockPos> queue = new ArrayDeque<>(); queue.add(unseen.iterator().next()); boolean anchored = false;
				while (!queue.isEmpty()) {
					BlockPos p = queue.remove(); if (!unseen.remove(p)) continue;
					anchored |= p.getY() < 2 && support.contains(p.atY(0)) || p.getX() == 0 || p.getX() == 47 || p.getZ() == 0 || p.getZ() == 47;
					for (Direction d : Direction.values()) if (unseen.contains(p.relative(d))) queue.add(p.relative(d));
				}
				expect(anchored, "ruined assembly left a detached interior island"); collapsed++;
			}
			for (var b : NetherMegaSupports.solidBlocks(template(doorway.template())))
				if (!solids.contains(b.pos().offset(21, 1, 0))) doorwayDamage++;
			expect(ArchitectureChecks.blocks(result).equals(ArchitectureChecks.blocks(NetherMegaAssembly.template(AssemblyChecks::template,
				NetherMegaAssembly.Spec.load(spec.save())))), "saved assembly ruin changed");
		}
		expect(collapsed > 0 && doorwayDamage > 0, "ruin grounding/doorway erosion coverage");
		System.out.println("PASS: ruined combined room/floor/architecture graphs have only anchored components; removed doorway blocks=" + doorwayDamage + ".");
	}
}
