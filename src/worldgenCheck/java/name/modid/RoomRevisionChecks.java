package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import java.util.*;
import static name.modid.WorldGenerationChecks.*;

final class RoomRevisionChecks {
	static void run() throws Exception {
		windows(); foundations(); erosion();
	}
	private static void windows() {
		for (var slot : NetherMegaWindows.slots("room")) {
			boolean negativeFace = slot.id().startsWith("room_w") || slot.id().startsWith("room_n");
			expect(slot.sourceX() == (negativeFace ? 0 : 7), "room window facade faces outside instead of inside");
		}
		Set<Object> variants = new HashSet<>();
		for (int window = 0; window < 9; window++) {
			var a = new NetherMegaArchitecture.Spec("closed_1", "closed_1", "crossroads_small", 15, 0, 0, "default", window);
			var blocks = ArchitectureChecks.blocks(NetherMegaAssembly.template(AssemblyChecks::template, new NetherMegaAssembly.Spec(a, 1, List.of())));
			Map<BlockPos, Object> facade = new HashMap<>();
			for (int z = 5; z < 11; z++) for (int y = 3; y <= 8; y++) {
				BlockPos p = new BlockPos(2, y, z); facade.put(p, blocks.getOrDefault(p, Blocks.AIR.defaultBlockState()));
				if (window == 8) expect(blocks.get(p).is(Blocks.NETHER_BRICKS), "window_none room facade");
			}
			variants.add(facade);
		}
		expect(variants.size() == 9, "room must expose all nine zone window designs");
		System.out.println("PASS: nine distinct room window facades, including window_none.");
	}
	private static void foundations() throws Exception {
		int cases = 0;
		for (String family : List.of("pillars_3", "pillars_7", "pillars_8")) for (int mask = 1; mask < 16; mask++) for (int floorY : new int[]{46, 58}) {
			String module = NetherMegaStructure.templateForMask(mask, false).getPath().substring("nether_megastructure/layout/".length());
			int rooms = (1 << NetherMegaRooms.slots(module).size()) - 1; if (rooms == 0) continue;
			var id = NetherMegaPlanner.base(family + "/" + family);
			var a = new NetherMegaArchitecture.Spec("ribcage", "ribcage", module, mask, 0, 0, "default", 0).withFoundation(id);
			var assembly = new NetherMegaAssembly.Spec(a, rooms, List.of());
			StructureTemplate pillar = load(id);
			var base = NetherMegaFoundationGeometry.template(NetherMegaSupports.encode(List.of(), floorY), pillar, assembly, floorY);
			var blocks = ArchitectureChecks.blocks(base);
			var contacts = NetherMegaFoundationGeometry.roomContacts(assembly);
			expect(!contacts.isEmpty(), "room has no support contacts");
			for (BlockPos cap : contacts) expect(blocks.containsKey(cap.atY(floorY - 1)), "room cap missing under floor");
			expect(blocks.keySet().stream().allMatch(p -> p.getX() >= 0 && p.getX() < 48 && p.getZ() >= 0 && p.getZ() < 48 && p.getY() >= 0 && p.getY() < floorY), "room support bounds");
			Set<BlockPos> grounded = ground(blocks.keySet());
			expect(grounded.containsAll(blocks.keySet()), "room support not connected to bedrock"); cases++;
		}
		System.out.println("PASS: " + cases + " room support family/mask/floor cases, exact caps and bedrock connectivity.");
	}
	private static Set<BlockPos> ground(Set<BlockPos> blocks) {
		Set<BlockPos> result = new HashSet<>(); ArrayDeque<BlockPos> q = new ArrayDeque<>();
		for (BlockPos p : blocks) if (p.getY() == 0) q.add(p);
		while (!q.isEmpty()) { BlockPos p = q.remove(); if (!result.add(p)) continue;
			for (Direction d : Direction.values()) { BlockPos n = p.relative(d); if (blocks.contains(n) && !result.contains(n)) q.add(n); }
		}
		return result;
	}
	private static void erosion() throws Exception {
		int damagedBases = 0, damagedTrees = 0, tinyHoles = 0, changed = 0;
		for (String set : List.of("alley", "ribcage", "closed_1", "closed_2", "open_1", "open_2")) for (int seed = 1; seed <= 24; seed++) {
			String family = List.of("pillars_3", "pillars_7", "pillars_8").get(seed % 3);
			var id = NetherMegaPlanner.base(family + "/" + family);
			var intact = new NetherMegaArchitecture.Spec(set, set, "crossroads_small", 15, 0, 0, "default", seed % 9, 0, 0, seed).withFoundation(id);
			var ruined = new NetherMegaArchitecture.Spec(set, set, "crossroads_small", 15, 0, 0, "default", seed % 9, 0, 0, seed, true, true, 1, seed, 15, id.getPath());
			var before = NetherMegaAssembly.template(AssemblyChecks::template, new NetherMegaAssembly.Spec(intact, 15, List.of()));
			var after = NetherMegaAssembly.template(AssemblyChecks::template, new NetherMegaAssembly.Spec(ruined, 15, List.of()));
			var original = ArchitectureChecks.blocks(before); var surviving = ArchitectureChecks.blocks(after);
			expect(surviving.size() >= original.size() * .68, "ruin exceeded 32% budget: " + set + "/" + seed);
			Set<BlockPos> removed = new HashSet<>(original.keySet()); removed.removeAll(surviving.keySet());
			if (!removed.isEmpty()) changed++;
			for (BlockPos p : removed) if (Arrays.stream(Direction.values()).noneMatch(d -> removed.contains(p.relative(d)))) tinyHoles++;
			if (set.equals("alley")) {
				for (var tree : NetherMegaTrees.groups(NetherMegaSupports.solidBlocks(before))) {
					long kept = tree.stream().filter(surviving::containsKey).count(); expect(kept == 0 || kept == tree.size(), "partial alley tree/soil/trapdoor after erosion");
					if (kept == 0) damagedTrees++;
				}
				for (var b : NetherMegaSupports.solidBlocks(before)) if (b.state().is(Blocks.NETHER_WART_BLOCK))
					expect(NetherMegaTrees.groups(NetherMegaSupports.solidBlocks(before)).stream().anyMatch(g -> g.contains(b.pos())), "room join left orphaned foliage");
			}
			var supportSpec = new NetherMegaSupports.Spec(15, null, 58, false, -1, false, family.equals("pillars_7"), false);
			var base = NetherMegaSupports.buildTemplate(load(supportSpec.module()), load(id), supportSpec);
			var intactBase = NetherMegaFoundationGeometry.template(base, load(id), new NetherMegaAssembly.Spec(intact, 15, List.of()), 58);
			var brokenBase = NetherMegaFoundationGeometry.template(base, load(id), new NetherMegaAssembly.Spec(ruined, 15, List.of()), 58);
			var fullBase = ArchitectureChecks.blocks(intactBase); var keptBase = ArchitectureChecks.blocks(brokenBase);
			if (fullBase.size() > keptBase.size()) damagedBases++;
			expect(keptBase.size() >= fullBase.size() * .75, "foundation damage budget");
			expect(ground(keptBase.keySet()).containsAll(keptBase.keySet()), "ruined foundation floating fragment");
			Set<BlockPos> contacts = new HashSet<>();
			for (BlockPos p : fullBase.keySet()) if (p.getY() == 57) contacts.add(p.atY(0));
			Set<BlockPos> cuts = NetherMegaRuins.contactCuts(ruined, contacts);
			expect(!cuts.isEmpty(), "support top is still invulnerable");
			for (BlockPos p : fullBase.keySet()) if (p.getY() >= 55)
				expect(keptBase.containsKey(p) != cuts.contains(p.atY(0)), "capital erosion differs from joint cut " + family + "/" + seed + " at " + p + " kept=" + keptBase.containsKey(p) + " cut=" + cuts.contains(p.atY(0)));
			for (BlockPos p : contacts) for (int y = 0; y < 2; y++) if (original.containsKey(p.atY(y)))
				expect(surviving.containsKey(p.atY(y)) != cuts.contains(p), "floor/capital cuts do not agree: " + family + "/" + seed);
		}
		expect(damagedBases > 30 && damagedTrees > 0 && tinyHoles > 0 && changed > 100, "insufficient damage coverage");
		System.out.println("PASS: bounded ruins in 144 assemblies; damaged=" + changed + ", weathered bases=" + damagedBases + ", atomic trees removed=" + damagedTrees + ", single-block chips=" + tinyHoles + ".");
	}
}
