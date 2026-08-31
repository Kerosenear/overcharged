package name.modid;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import static name.modid.WorldGenerationChecks.*;

final class BiomeChecks {
	static NetherMegaConfig config() throws Exception {
		try (var reader = new InputStreamReader(Objects.requireNonNull(BiomeChecks.class.getResourceAsStream(
			"/data/overcharged/worldgen/structure/nether_megastructure.json")), StandardCharsets.UTF_8)) {
			return NetherMegaConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader).getAsJsonObject().get("planning")).getOrThrow();
		}
	}
	static void run() throws Exception {
		geometry();
		var c = config();
		checkProfiles(c);
		for (String invalid : List.of("{\"min_sectors\":21,\"max_sectors\":20}", "{\"layout_family\":\"typo\"}", "{\"weight\":-1}"))
			expect(NetherMegaBiomes.Profile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(invalid)).error().isPresent(), "invalid biome profile accepted");
		int totalDefault = 0, totalPath = 0, totalOldCity = 0, totalPipes = 0;
		int pathPatchCount = 0, oldCityPatchCount = 0, pipesPatchCount = 0;
		int pathSmallest = 999, pathLargest = 0, oldCitySmallest = 999, oldCityLargest = 0, pipesSmallest = 999, pipesLargest = 0;
		int ordinaryJunctions = 0, narrowJunctions = 0, ordinaryCells = 0, narrowCells = 0, boundaries = 0, restoredSupports = 0;
		int pipeCells = 0, pipeThreeWays = 0;
		final int scan = 96;
		for (long seed : new long[]{1, 42, -1}) {
			var map = new NetherMegaBiomes.MapPlanner(seed, c);
			var again = new NetherMegaBiomes.MapPlanner(seed, c);
			Set<NetherMegaBiomes.Pos> path = new HashSet<>(), oldCity = new HashSet<>(), pipes = new HashSet<>();
			Map<NetherMegaBiomes.Pos, String> expectedBiomes = new HashMap<>();
			for (int z = -scan; z < scan; z++) for (int x = -scan; x < scan; x++) {
				String biome = map.biome(x, z);
				if (NetherMegaStructure.isEmptySector(seed, x, z, c.layout())) { expect(biome.equals("default"), "biome in empty sector"); continue; }
				var pos = new NetherMegaBiomes.Pos(x, z); expectedBiomes.put(pos, biome);
				if (biome.equals("pathways")) { totalPath++; path.add(pos); }
				else if (biome.equals("old_city")) { totalOldCity++; oldCity.add(pos); }
				else if (biome.equals("pipes")) { totalPipes++; pipes.add(pos); }
				else { expect(biome.equals("default"), "unknown generated biome " + biome); totalDefault++; }
			}
			for (int z = scan - 1; z >= -scan; z--) for (int x = scan - 1; x >= -scan; x--)
				expect(again.biome(x, z).equals(expectedBiomes.getOrDefault(new NetherMegaBiomes.Pos(x, z), "default")), "biome lookup order/eviction");
			int[] pathSizes = componentSizes(path, 5, 20, "pathways");
			checkPatchIdentity(path, map, "pathways");
			pathPatchCount += pathSizes[0]; pathSmallest = Math.min(pathSmallest, pathSizes[1]); pathLargest = Math.max(pathLargest, pathSizes[2]);
			int[] oldCitySizes = componentSizes(oldCity, 1, 3, "old_city");
			checkPatchIdentity(oldCity, map, "old_city");
			oldCityPatchCount += oldCitySizes[0]; oldCitySmallest = Math.min(oldCitySmallest, oldCitySizes[1]); oldCityLargest = Math.max(oldCityLargest, oldCitySizes[2]);
			int[] pipesSizes = componentSizes(pipes, 20, 40, "pipes");
			checkPatchIdentity(pipes, map, "pipes"); checkElongated(pipes);
			pipesPatchCount += pipesSizes[0]; pipesSmallest = Math.min(pipesSmallest, pipesSizes[1]); pipesLargest = Math.max(pipesLargest, pipesSizes[2]);
			var planner = new NetherMegaPlanner(seed, c);
			for (Set<NetherMegaBiomes.Pos> patch : components(oldCity)) checkConnectedModules(patch, planner);
			// Sorting makes cache use and runtime representative of chunk traversal.
			var ordered = new ArrayList<>(path); ordered.sort(Comparator.comparingInt(NetherMegaBiomes.Pos::z).thenComparingInt(NetherMegaBiomes.Pos::x));
			for (var sector : ordered) {
				var before = NetherMegaStructure.createLayout(seed, sector.x(), sector.z(), c.layout(), 0, null);
				for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
					if (before.active()[z][x]) { ordinaryCells++; if (Integer.bitCount(before.mask()[z][x]) >= 3) ordinaryJunctions++; }
					int cx = sector.x() * 3 + x, cz = sector.z() * 3 + z;
					var t = planner.tile(cx, cz); var f = planner.foundation(cx, cz);
					if (t == null) { expect(f == null, "pathways support in empty cell"); continue; }
					narrowCells++; if (Integer.bitCount(t.mask()) >= 3) narrowJunctions++;
					expect(t.narrow() && t.biome().equals("pathways") && !t.platform() && t.floorY() == 47 && t.low() == null, "pathways profile rules");
					expect(f != null && f.template().equals(NetherMegaPlanner.base("pillars_9/pillars_9")), "pathways foundation must ONLY use pillars_9");
					for (Direction side : SIDES) if ((t.mask() & bit(side)) != 0) {
						var n = planner.tile(cx + side.getStepX(), cz + side.getStepZ());
						expect(n != null && (n.mask() & bit(side.getOpposite())) != 0, "broken biome-boundary port");
						expect(surface(t, side) == surface(n, side.getOpposite()), "biome-boundary step");
						if (!n.narrow()) boundaries++;
					}
				}
			}
			for (var sector : oldCity) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				int cx = sector.x() * 3 + x, cz = sector.z() * 3 + z;
				var t = planner.tile(cx, cz); var f = planner.foundation(cx, cz);
				if (t == null) { expect(f == null, "old_city support in empty cell"); continue; }
				expect(!t.narrow() && t.family() == NetherMegaBiomes.Family.SMALL && t.biome().equals("old_city") && !t.platform() && t.floorY() == 46 && t.low() == null,
					"old_city profile rules at " + cx + "," + cz + ": " + t);
				boolean edge = false; for (Direction side : SIDES) edge |= planner.tile(cx + side.getStepX(), cz + side.getStepZ()) == null;
				if (edge || c.foundations().alwaysSupportedModules().contains(t.moduleName()))
					expect(f != null && (f.template().equals(NetherMegaPlanner.base("pillars_3/pillars_3")) || f.template().equals(NetherMegaPlanner.base("pillars_7/pillars_7"))
						|| f.template().equals(NetherMegaPlanner.base("pillars_8/pillars_8"))), "old_city must use default pillar families");
				else expect(f == null, "old_city must follow the default disabled-interior rule");
				expect(planner.architecture(cx, cz) == null, "old_city received a regular architecture set");
				for (Direction side : SIDES) if ((t.mask() & bit(side)) != 0) {
					var n = planner.tile(cx + side.getStepX(), cz + side.getStepZ());
					expect(n != null && (n.mask() & bit(side.getOpposite())) != 0, "broken old_city boundary port");
					expect(surface(t, side) == surface(n, side.getOpposite()), "old_city boundary step");
				}
			}
			for (var sector : pipes) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				int cx = sector.x() * 3 + x, cz = sector.z() * 3 + z;
				var tile = planner.tile(cx, cz); var foundation = planner.foundation(cx, cz);
				if (tile == null) { expect(foundation == null, "pipes support in empty cell"); continue; }
				expect(tile.narrow() && tile.biome().equals("pipes") && !tile.platform() && tile.floorY() == 47 && tile.low() == null,
					"pipes profile rules");
				int degree = Integer.bitCount(tile.mask()); pipeCells++; if (degree == 3) pipeThreeWays++;
				expect(degree < 4, "pipes generated a crossroads module");
				expect(foundation != null && foundation.template().equals(NetherMegaPlanner.base("pillars_9/pillars_9")), "pipes foundation must use pillars_9");
				var architecture = planner.architecture(cx, cz);
				expect(architecture != null && architecture.set().equals("pipes") && architecture.variant().equals("pipe"), "pipes architecture override missing");
			}
			for (int z = -48; z < 48; z++) for (int x = -48; x < 48; x++) {
				var t = planner.tile(x, z); if (t == null || !t.biome().equals("default") || t.platform() || t.narrow() || !c.foundations().alwaysSupportedModules().contains(t.moduleName())) continue;
				var f = planner.foundation(x, z);
				expect(f != null && (f.template().equals(NetherMegaPlanner.base("pillars_3/pillars_3")) || f.template().equals(NetherMegaPlanner.base("pillars_7/pillars_7"))
					|| f.template().equals(NetherMegaPlanner.base("pillars_8/pillars_8"))), "unfounded default junction");
				boolean surrounded = true; for (Direction d : SIDES) surrounded &= planner.tile(x + d.getStepX(), z + d.getStepZ()) != null;
				if (surrounded) restoredSupports++;
			}
		}
		double ratio = totalPath / (double) totalDefault, oldCityRatio = totalOldCity / (double) totalDefault, pipesRatio = totalPipes / (double) totalDefault;
		// Weights are allocation weights, while the one-sector no-merge guard also
		// remains default terrain. Exact area ratios are therefore intentionally
		// lower than the configured weights once several profiles coexist.
		expect(ratio > .07 && ratio < .24, "implausible pathways coverage for reduced allocation weight " + ratio);
		expect(oldCityRatio > .10 && oldCityRatio < .50, "old_city must remain frequent but bounded by patch guards " + oldCityRatio);
		expect(pipesRatio > .10 && pipesRatio < .55, "pipes area coverage missing/unbounded " + pipesRatio);
		expect(c.biomes().profiles().get("pathways").weight() == .35 && NetherMegaBiomes.Profile.PATHWAYS.weight() == .35, "pathways JSON/fallback frequency mismatch");
		expect(c.biomes().profiles().get("pipes").weight() == .55 && NetherMegaBiomes.Profile.PIPES.weight() == .55, "pipes JSON/fallback frequency mismatch");
		expect(c.biomes().profiles().get("old_city").weight() == .35 && NetherMegaBiomes.Profile.OLD_CITY.weight() == .35, "old_city JSON/default weight");
		expect(pathSmallest == 5 && pathLargest == 20 && pathPatchCount > 100, "missing variable pathways size coverage");
		expect(oldCitySmallest == 1 && oldCityLargest == 3 && oldCityPatchCount > 100, "missing variable old_city size coverage");
		expect(pipesSmallest == 20 && pipesLargest == 40 && pipesPatchCount > 20, "missing variable pipes size coverage");
		double pipesPatchRatio = pipesPatchCount / (double) (pathPatchCount + oldCityPatchCount);
		expect(pipesPatchRatio > .08 && pipesPatchRatio < .12, "pipes must occur about once per ten other named biome instances " + pipesPatchRatio);
		expect(narrowJunctions / (double) narrowCells < ordinaryJunctions / (double) ordinaryCells * .65, "pathways did not substantially reduce junction frequency");
		expect(pipeThreeWays / (double) pipeCells < .08, "pipes contains too many T junctions " + pipeThreeWays + "/" + pipeCells);
		expect(boundaries > 100 && restoredSupports > 100, "insufficient transition/restored support coverage");
		System.out.println("PASS: biomes default/pathways/old_city/pipes=" + totalDefault + "/" + totalPath + "/" + totalOldCity + "/" + totalPipes
			+ " ratios=" + ratio + "/" + oldCityRatio + "/" + pipesRatio + "; pathways " + pathPatchCount + " patches size=" + pathSmallest + ".." + pathLargest
			+ ", old_city " + oldCityPatchCount + " patches size=" + oldCitySmallest + ".." + oldCityLargest
			+ ", pipes " + pipesPatchCount + " chains size=" + pipesSmallest + ".." + pipesLargest + "; " + boundaries + " mixed seams.");
		System.out.println("Junction fractions on the same sectors: default=" + ordinaryJunctions + "/" + ordinaryCells + ", pathways=" + narrowJunctions + "/" + narrowCells);
		render(c, 1, 96, 3);
	}
	private static void checkElongated(Set<NetherMegaBiomes.Pos> cells) {
		for (Set<NetherMegaBiomes.Pos> component : components(cells)) {
			int edges = 0, maximumDegree = 0;
			for (var p : component) {
				int degree = 0; for (Direction d : SIDES)
					if (component.contains(new NetherMegaBiomes.Pos(p.x() + d.getStepX(), p.z() + d.getStepZ()))) degree++;
				edges += degree; maximumDegree = Math.max(maximumDegree, degree);
			}
			expect(edges / 2 == component.size() - 1 && maximumDegree <= 2, "pipes sector patch is not one self-avoiding chain");
		}
	}
	private static int[] componentSizes(Set<NetherMegaBiomes.Pos> cells, int minimum, int maximum, String name) {
		int patches = 0, smallest = 999, largest = 0;
		for (Set<NetherMegaBiomes.Pos> component : components(cells)) {
			int count = component.size();
			expect(count >= minimum && count <= maximum, name + " fragment or merged oversized biome: " + count);
			patches++; smallest = Math.min(smallest, count); largest = Math.max(largest, count);
		}
		return new int[]{patches, smallest, largest};
	}
	private static List<Set<NetherMegaBiomes.Pos>> components(Set<NetherMegaBiomes.Pos> cells) {
		Set<NetherMegaBiomes.Pos> unseen = new HashSet<>(cells); List<Set<NetherMegaBiomes.Pos>> result = new ArrayList<>();
		while (!unseen.isEmpty()) {
			var root = unseen.iterator().next(); unseen.remove(root); Set<NetherMegaBiomes.Pos> component = new HashSet<>();
			ArrayDeque<NetherMegaBiomes.Pos> queue = new ArrayDeque<>(); queue.add(root);
			while (!queue.isEmpty()) { var p = queue.removeFirst(); component.add(p);
				for (Direction side : SIDES) { var n = new NetherMegaBiomes.Pos(p.x() + side.getStepX(), p.z() + side.getStepZ()); if (unseen.remove(n)) queue.add(n); }
			}
			result.add(component);
		}
		return result;
	}
	private static void checkPatchIdentity(Set<NetherMegaBiomes.Pos> cells, NetherMegaBiomes.MapPlanner planner, String name) {
		Set<NetherMegaBiomes.Pos> roots = new HashSet<>();
		for (Set<NetherMegaBiomes.Pos> component : components(cells)) {
			Set<NetherMegaBiomes.Pos> componentRoots = new HashSet<>(); for (var sector : component) componentRoots.add(planner.zone(sector.x(), sector.z()));
			expect(componentRoots.size() == 1, name + " component contains interrupted/reused biome instances");
			expect(roots.add(componentRoots.iterator().next()), name + " biome instance resumes in a disconnected component");
		}
	}
	private static void checkConnectedModules(Set<NetherMegaBiomes.Pos> sectors, NetherMegaPlanner planner) {
		Set<NetherMegaPlanner.Cell> modules = new HashSet<>();
		for (var sector : sectors) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
			var cell = new NetherMegaPlanner.Cell(sector.x() * 3 + x, sector.z() * 3 + z);
			var tile = planner.tile(cell.x(), cell.z()); if (tile != null && tile.biome().equals("old_city")) modules.add(cell);
		}
		expect(!modules.isEmpty(), "old_city patch has no applied modules");
		Set<NetherMegaPlanner.Cell> reached = new HashSet<>(); ArrayDeque<NetherMegaPlanner.Cell> queue = new ArrayDeque<>(); queue.add(modules.iterator().next());
		while (!queue.isEmpty()) {
			var cell = queue.removeFirst(); if (!reached.add(cell)) continue; var tile = planner.tile(cell.x(), cell.z());
			for (Direction side : SIDES) if ((tile.mask() & bit(side)) != 0) { var next = cell.neighbour(side); if (modules.contains(next)) queue.add(next); }
		}
		expect(reached.size() == modules.size(), "old_city sector patch contains disconnected applied modules " + reached.size() + "/" + modules.size());
	}
	private static int surface(NetherMegaPlanner.Tile t, Direction side) { return t.floorY() + (t.narrow() ? 0 : 1) + (t.low() != null && side != t.low() ? 12 : 0); }
	private static void checkProfiles(NetherMegaConfig c) {
		var narrow = NetherMegaBiomes.Profile.builder().weight(.1).size(5, 20).family(NetherMegaBiomes.Family.EXTRA_SMALL)
			.sparsePaths(10, 1, 1.5).onlyFoundation(NetherMegaPlanner.base("pillars_5/pillars_5")).build();
		// A second, independently configured biome needs no hardcoded name in the planner.
		var wide = NetherMegaBiomes.Profile.builder().weight(.1).size(5, 10)
			.platforms(new NetherMegaConfig.Platforms(Map.of(), 1, 1, 1, 4, 64))
			.onlyFoundation(NetherMegaPlanner.base("pillars_4/pillars_4"))
			.layout(new NetherMegaConfig.Layout(0, 0, 0, 0, 0, 0, 0, 0)).build();
		Map<String, NetherMegaBiomes.Profile> first = new LinkedHashMap<>(), second = new LinkedHashMap<>();
		first.put("thin", narrow); first.put("wide", wide); second.put("wide", wide); second.put("thin", narrow);
		var a = new NetherMegaConfig(c.layout(), c.platforms(), c.foundations(), c.cracks(), new NetherMegaBiomes.Settings(32, first));
		var b = new NetherMegaConfig(c.layout(), c.platforms(), c.foundations(), c.cracks(), new NetherMegaBiomes.Settings(32, second));
		var forward = new NetherMegaPlanner(42, a); var reverse = new NetherMegaPlanner(42, b);
		Map<NetherMegaPlanner.Cell, List<Object>> snapshots = new LinkedHashMap<>(); Set<String> seen = new HashSet<>();
		for (int z = -64; z < 64; z++) for (int x = -64; x < 64; x++) {
			var t = forward.tile(x, z); var f = forward.foundation(x, z);
			snapshots.put(new NetherMegaPlanner.Cell(x, z), Arrays.asList(t, f));
			if (t == null) continue;
			seen.add(t.biome());
			if (t.biome().equals("thin")) expect(t.narrow() && !t.platform() && f.template().equals(NetherMegaPlanner.base("pillars_5/pillars_5")), "renamed narrow biome inheritance");
			if (t.biome().equals("wide")) {
				int pair = forward.platformPairMask(new NetherMegaPlanner.Cell(x, z));
				expect(!t.narrow() && f.template().equals(pair == 0 ? NetherMegaPlanner.base("pillars_4/pillars_4") : PlannerChecks.solidId(pair)), "custom platform/foundation profile with pair priority");
			}
			for (Direction d : SIDES) if ((t.mask() & bit(d)) != 0) {
				var n = forward.tile(x + d.getStepX(), z + d.getStepZ());
				expect(n != null && (n.mask() & bit(d.getOpposite())) != 0 && surface(t, d) == surface(n, d.getOpposite()), "profile overrides changed global shared exits");
			}
		}
		expect(seen.equals(Set.of("default", "thin", "wide")), "multiple biome composition coverage");
		var ordered = new ArrayList<>(snapshots.keySet()); Collections.reverse(ordered);
		for (var p : ordered) expect(snapshots.get(p).equals(Arrays.asList(reverse.tile(p.x(), p.z()), reverse.foundation(p.x(), p.z()))), "profile insertion/lookup order");
		for (int i = 0; i < 80; i++) reverse.tile(4000 + i * 100, -4000 - i * 100);
		for (int i = 0; i < ordered.size(); i += 137) {
			var p = ordered.get(i); expect(snapshots.get(p).equals(Arrays.asList(reverse.tile(p.x(), p.z()), reverse.foundation(p.x(), p.z()))), "biome geometry cache eviction");
		}
		System.out.println("PASS: multiple named profiles, overrides, reverse map/query order and biome/tile cache eviction.");
	}
	private static void geometry() throws Exception {
		var support = load(NetherMegaPlanner.base("pillars_9/pillars_9"));
		int seams = 0;
		for (int mask = 1; mask < 16; mask++) {
			var raw = load(NetherMegaNarrowLayouts.id(mask));
			var fitted = NetherMegaNarrowLayouts.template(raw, mask);
			var floor = placed(fitted, new BlockPos(0, 47, 0), new StructurePlaceSettings());
			Set<BlockPos> expected = expectedNarrow(mask);
			expect(floor.keySet().equals(expected), "narrow floor gap/axis/rotation mask=" + mask);
			for (BlockPos origin : List.of(new BlockPos(0, 47, 0), new BlockPos(-144, 47, -144), new BlockPos(96, 47, 96)))
				checkClipping(fitted, origin, Rotation.NONE, origin.atY(0), placed(fitted, origin, new StructurePlaceSettings()));
			var spec = NetherMegaSupports.Spec.narrow(mask, 47);
			expect(NetherMegaSupports.Spec.load(spec.save()).equals(spec), "narrow support save/load");
			var base = NetherMegaSupports.buildTemplate(raw, support, spec);
			var baseBlocks = placed(base, BlockPos.ZERO, new StructurePlaceSettings());
			int caps = 0, feet = 0;
			for (BlockPos pos : baseBlocks.keySet()) {
				expect(pos.getX() >= 0 && pos.getX() < 48 && pos.getZ() >= 0 && pos.getZ() < 48 && pos.getY() >= 0 && pos.getY() <= 46, "pillars_9 outside cell/through floor");
				if (pos.getY() == 46) { expect(floor.containsKey(pos.above()) || floor.containsKey(pos.above().east()) || floor.containsKey(pos.above().west())
					|| floor.containsKey(pos.above().north()) || floor.containsKey(pos.above().south()), "pillars_9 capital misses narrow path"); caps++; }
				if (pos.getY() == 0) feet++;
			}
			expect(caps == Integer.bitCount(mask) * 4 && feet == Integer.bitCount(mask) * 2, "pillars_9 cap/shaft count");
			checkClipping(base, BlockPos.ZERO, Rotation.NONE, BlockPos.ZERO, baseBlocks);
			String module = NetherMegaNarrowLayouts.id(mask).getPath().substring("nether_megastructure/layout/".length());
			var pipeSpec = new NetherMegaArchitecture.Spec("pipes", "pipe", module, mask, 0, 0, "pipes", 0);
			var pipe = NetherMegaArchitectureGeometry.template(load(pipeSpec.template()), pipeSpec);
			var pipeBlocks = ArchitectureChecks.blocks(pipe);
			expect(!pipeBlocks.isEmpty() && pipeBlocks.keySet().stream().allMatch(p -> p.getX() >= 0 && p.getX() < 48 && p.getZ() >= 0 && p.getZ() < 48),
				"pipes architecture escaped its cell");
			for (Direction side : SIDES) if ((mask & bit(side)) != 0)
				for (int lane : new int[]{23, 24}) for (int y = 0; y <= 2; y++) {
					int x = side == Direction.WEST ? 0 : side == Direction.EAST ? 47 : lane;
					int z = side == Direction.NORTH ? 0 : side == Direction.SOUTH ? 47 : lane;
					expect(!pipeBlocks.containsKey(new BlockPos(x, y, z)), "pipe shell blocked an extra-small entrance mask=" + mask + " side=" + side + " at " + new BlockPos(x, y, z));
				}
			for (int other = 1; other < 16; other++) for (Direction side : SIDES) {
				if ((mask & bit(side)) == 0 || (other & bit(side.getOpposite())) == 0) continue;
				for (boolean narrow : new boolean[]{false, true}) {
					var id = narrow ? NetherMegaNarrowLayouts.id(other) : NetherMegaStructure.templateForMask(other, false);
					var r = narrow ? Rotation.NONE : NetherMegaStructure.rotationForMask(other, null);
					var template = narrow ? NetherMegaNarrowLayouts.template(load(id), other) : load(id);
					BlockPos origin = narrow ? new BlockPos(side.getStepX() * 48, 47, side.getStepZ() * 48)
						: NetherMegaStructure.placementFor(id, r, side.getStepX() * 48, side.getStepZ() * 48, 46);
					var neighbour = placed(template, origin, new StructurePlaceSettings().setRotation(r));
					int contacts = 0;
					for (BlockPos pos : floor.keySet()) if (onFace(side, pos.getX(), pos.getZ())) { expect(neighbour.containsKey(pos.relative(side)), "extra-small/normal seam gap"); contacts++; }
					expect(contacts == 2, "seam width"); seams++;
				}
			}
		}
		System.out.println("PASS: all 15 two-wide narrow masks, 3 origins, 15 pillars_9 assemblies, " + seams + " actual narrow/narrow and narrow/default block seams.");
	}
	private static Set<BlockPos> expectedNarrow(int mask) {
		Set<BlockPos> canonical = new HashSet<>(); int degree = Integer.bitCount(mask); boolean straight = degree == 1 || degree == 2 && (mask == 5 || mask == 10);
		if (degree == 1) for (int z = 0; z < 19; z++) for (int x = 23; x <= 24; x++) canonical.add(new BlockPos(x, 47, z));
		else if (straight) for (int z = 0; z < 48; z++) for (int x = 23; x <= 24; x++) canonical.add(new BlockPos(x, 47, z));
		else {
			int south = degree == 4 ? 47 : 24;
			for (int z = 0; z <= south; z++) for (int x = 23; x <= 24; x++) canonical.add(new BlockPos(x, 47, z));
			for (int x = 0; x < (degree >= 3 ? 48 : 25); x++) for (int z = 23; z <= 24; z++) canonical.add(new BlockPos(x, 47, z));
		}
		Rotation rotation = NetherMegaStructure.rotationForMask(mask, null); Set<BlockPos> result = new HashSet<>();
		for (BlockPos p : canonical) result.add(NetherMegaNarrowLayouts.rotate(p.atY(0), rotation).atY(47)); return result;
	}
	static void render(NetherMegaConfig c, long seed, int radius, int scale) throws Exception {
		if (radius < 1 || radius > 256 || scale < 1 || scale > 12) throw new IllegalArgumentException("radius: 1..256 sectors; scale: 1..12 pixels");
		var planner = new NetherMegaPlanner(seed, c);
		final int size = radius * 2 * scale;
		BufferedImage image = new BufferedImage(Math.max(600, size), size + 65, BufferedImage.TYPE_INT_RGB); Graphics2D g = image.createGraphics();
		g.setColor(new Color(18, 21, 27)); g.fillRect(0, 0, image.getWidth(), image.getHeight());
		StringBuilder csv = new StringBuilder("sector_x,sector_z,block_x,block_z,biome,empty\n");
		Map<String, Integer> counts = new TreeMap<>();
		for (int z = -radius; z < radius; z++) for (int x = -radius; x < radius; x++) {
			boolean empty = NetherMegaStructure.isEmptySector(seed, x, z, c.layout());
			String biome = planner.biome(x, z);
			counts.merge(empty ? "empty" : biome, 1, Integer::sum);
			csv.append(x).append(',').append(z).append(',').append(x * 144).append(',').append(z * 144).append(',').append(biome).append(',').append(empty).append('\n');
			g.setColor(empty ? new Color(18, 21, 27) : biome.equals("pathways") ? new Color(56, 204, 167)
				: biome.equals("old_city") ? new Color(196, 133, 73) : biome.equals("pipes") ? new Color(235, 62, 76) : new Color(106, 92, 98));
			g.fillRect((x + radius) * scale, (z + radius) * scale, scale, scale);
		}
		g.setColor(Color.WHITE); g.drawString("seed=" + seed + " | 1 square = 144x144 blocks | east >, south v", 8, size + 18);
		g.drawString("grey: default | green: pathways | orange: old_city | red: pipes | dark: empty", 8, size + 36);
		g.drawString("sector x/z: " + -radius + " .. " + (radius - 1), 8, size + 54);
		g.dispose(); String file = "biome-map-seed-" + seed;
		ImageIO.write(image, "png", Path.of(file + ".png").toFile());
		ImageIO.write(image, "png", Path.of("biome-map.png").toFile());
		java.nio.file.Files.writeString(Path.of(file + ".csv"), csv);
		System.out.println("MAP " + file + ": " + counts + "; allocated nonempty sectors (not module counts).");
	}
}
