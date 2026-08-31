package name.modid;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import static name.modid.WorldGenerationChecks.*;

/** Statistical, boundary and load-order checks independent of template geometry. */
final class PlannerChecks {
	static void run() throws Exception {
		var resource = PlannerChecks.class.getResourceAsStream("/data/overcharged/worldgen/structure/nether_megastructure.json");
		NetherMegaConfig config;
		try (var reader = new InputStreamReader(Objects.requireNonNull(resource), StandardCharsets.UTF_8)) {
			config = NetherMegaConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader).getAsJsonObject().get("planning")).getOrThrow();
		}
		expect(NetherMegaConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow().equals(NetherMegaConfig.DEFAULT), "config defaults");
		expect(NetherMegaConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"platforms\":{\"default_chance\":1.1}}")).error().isPresent(), "invalid chance accepted");
		expect(NetherMegaConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"layout\":{\"empty_cell_cluster_chance\":0.9,\"empty_cell_line_chance\":0.9}}")).error().isPresent(), "invalid pattern sum accepted");
		expect(NetherMegaConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"layout\":{\"floor_two_min_modules\":16,\"floor_two_max_modules\":3}}")).error().isPresent(), "reversed floor-two range accepted");
		expect(NetherMegaConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"platforms\":{\"chance_by_module\":{\"typo\":0.2}}}")).error().isPresent(), "unknown module accepted");
		expect(NetherMegaConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"foundations\":{\"pillars_3_weight\":0.8,\"pillars_8_weight\":0.4}}"))
			.error().isPresent(), "pillar family weights above one accepted");
		var encoded = NetherMegaConfig.CODEC.encodeStart(JsonOps.INSTANCE, config).getOrThrow();
		expect(config.equals(NetherMegaConfig.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow()), "config round trip");
		config = config.withoutBiomes().withoutPlatformSpacing(); // New integration rules have separate checks.
		int cells = 0, seams = 0, stairs = 0, platforms = 0, upperPlatforms = 0, upperSupported = 0, reduced = 0, inside = 0, bare = 0, adjacent = 0, same = 0;
		Set<Integer> upperSizes = new HashSet<>();
		int[] familyTotals = new int[3];
		Set<String> foundationKinds = new HashSet<>();
		Map<String, int[]> familiesByModule = new TreeMap<>();
		int[] authoredCopies = new int[3];
		for (long seed : new long[]{0, 1, -1, 42, 123456789, Long.MIN_VALUE, Long.MAX_VALUE}) {
			var forward = new NetherMegaPlanner(seed, config);
			var backward = new NetherMegaPlanner(seed, config);
			Map<NetherMegaPlanner.Cell, Snapshot> expected = new LinkedHashMap<>();
			Map<NetherMegaPlanner.Cell, ResourceLocation> regionFamily = new HashMap<>();
			for (int z = -36; z <= 36; z++) for (int x = -36; x <= 36; x++) {
				var t = forward.tile(x, z); var f = forward.foundation(x, z);
				expected.put(new NetherMegaPlanner.Cell(x, z), new Snapshot(t, f));
				if (t == null) { expect(f == null, "foundation under empty cell"); continue; }
				cells++;
				if (t.floorY() == NetherMegaStructure.FLOOR_TWO_Y) {
					expect(f != null, "floor-two module is floating without a foundation at " + x + "," + z);
					upperSupported++;
				}
				expect(t.template().getPath().startsWith("nether_megastructure/layout/") && !t.template().getPath().contains("extra_small"), "forbidden layout asset");
				if (f != null) {
					String name = f.template().getPath(); foundationKinds.add(name);
					expect(name.startsWith("nether_megastructure/base/") && !name.contains("pillars_1") && !name.contains("pillars_2") && !name.contains("pillars_5") && !name.contains("inner_corner"), "forbidden base " + name);
				}
				if (t.platform()) {
					platforms++;
					expect((t.floorY() == 46 || t.floorY() == 58) && t.low() == null && f != null, "unfounded platform");
					if (t.floorY() == 58) upperPlatforms++;
					int effective = 0, raw = 0;
					for (Direction side : SIDES) {
						int nx = x + side.getStepX(), nz = z + side.getStepZ();
						var n = forward.tile(nx, nz);
						if (n != null && n.platform() && n.floorY() == t.floorY()) {
							raw |= bit(side);
							if (!isP6(forward.foundation(nx, nz))) effective |= bit(side);
						}
					}
					if (!isP6(f)) {
						expect(f.solidMask() == effective, "pillars_6 still counted by neighbour " + x + "," + z);
						expect(f.template().equals(solidId(effective)), "wrong foundation shape " + effective + " " + f);
						if (raw != effective) reduced++;
					}
					if (Integer.bitCount(raw) >= 2) expect(!isP6(f), "P6 cascade: originally non-dead-end platform replaced");
				} else {
					boolean edge = false;
					for (Direction side : SIDES) edge |= forward.tile(x + side.getStepX(), z + side.getStepZ()) == null;
					if (edge || t.floorY() == NetherMegaStructure.FLOOR_TWO_Y || config.foundations().alwaysSupportedModules().contains(t.moduleName())) {
						expect(f != null && (f.template().equals(pillar(3)) || f.template().equals(pillar(7)) || f.template().equals(pillar(8))), "missing edge family");
						int family = f.template().equals(pillar(3)) ? 0 : f.template().equals(pillar(7)) ? 1 : 2;
						familyTotals[family]++;
						familiesByModule.computeIfAbsent(t.moduleName(), ignored -> new int[3])[family]++;
						var spec = new NetherMegaSupports.Spec(t.mask(), t.low(), t.floorY(), false, -1, false,
							family == 1 && config.foundations().densePillars7(), family == 0 && config.foundations().densePillars3());
						authoredCopies[family] += NetherMegaSupports.foundationStations(spec, family == 0 ? 5 : 6, family == 1 ? 12 : 6).size();
						int span = config.foundations().familyRegionCells();
						var key = new NetherMegaPlanner.Cell(Math.floorDiv(x, span), Math.floorDiv(z, span));
						var firstFamily = regionFamily.putIfAbsent(key, f.template());
						expect(firstFamily == null || firstFamily.equals(f.template()), "isolated family switch inside a coherent cluster / " + t.moduleName());
						for (Direction d : new Direction[]{Direction.EAST, Direction.SOUTH}) {
							var n = forward.tile(x + d.getStepX(), z + d.getStepZ());
							var nf = forward.foundation(x + d.getStepX(), z + d.getStepZ());
							if (n != null && !n.platform() && nf != null && (nf.template().equals(pillar(3)) || nf.template().equals(pillar(7)) || nf.template().equals(pillar(8)))) {
								adjacent++; if (f.template().equals(nf.template())) same++;
							}
						}
					} else { expect(f == null, "pillars_2 must be disabled by default"); bare++; }
				}
				if (t.low() != null) {
					stairs++; var low = forward.tile(x + t.low().getStepX(), z + t.low().getStepZ());
					var high = forward.tile(x - t.low().getStepX(), z - t.low().getStepZ());
					expect(low != null && low.floorY() == 46 && high != null && high.floorY() == 58, "stair must separate lower and upper components");
				}
				for (Direction side : SIDES) if ((t.mask() & bit(side)) != 0) {
					var n = forward.tile(x + side.getStepX(), z + side.getStepZ());
					expect(n != null && (n.mask() & bit(side.getOpposite())) != 0, "nonreciprocal planned seam");
					expect(height(t, side) == height(n, side.getOpposite()), "unequal seam heights including platforms");
					seams++;
				}
			}
			Set<NetherMegaPlanner.Cell> unseenUpper = new HashSet<>();
			for (int z = -34; z <= 34; z++) for (int x = -34; x <= 34; x++) {
				var tile = forward.tile(x, z); if (tile != null && tile.floorY() == 58) unseenUpper.add(new NetherMegaPlanner.Cell(x, z));
			}
			while (!unseenUpper.isEmpty()) {
				var root = unseenUpper.iterator().next(); unseenUpper.remove(root); ArrayDeque<NetherMegaPlanner.Cell> queue = new ArrayDeque<>(); queue.add(root);
				int size = 0, attachedStairs = 0;
				while (!queue.isEmpty()) {
					var cell = queue.removeFirst(); size++; var tile = forward.tile(cell.x(), cell.z());
					for (Direction d : SIDES) if ((tile.mask() & bit(d)) != 0) {
						var next = cell.neighbour(d); var neighbour = forward.tile(next.x(), next.z());
						if (neighbour != null && neighbour.low() != null) attachedStairs++;
						else if (unseenUpper.remove(next)) queue.add(next);
					}
				}
				expect(size >= config.layout().floorTwoMinModules() && size <= config.layout().floorTwoMaxModules(), "floor-two component size " + size);
				expect(attachedStairs == 1, "floor-two component must own exactly one stair"); upperSizes.add(size);
			}
			var reverse = new ArrayList<>(expected.keySet()); Collections.reverse(reverse);
			for (var c : reverse) expect(expected.get(c).equals(new Snapshot(backward.tile(c.x(), c.z()), backward.foundation(c.x(), c.z()))), "chunk-order dependence " + c);
			// Evict all region caches, then revisit: no accidental dependence on cached state.
			for (int i = 100; i < 180; i++) backward.tile(i * 24, -i * 24);
			for (var c : List.of(new NetherMegaPlanner.Cell(0, 0), new NetherMegaPlanner.Cell(-36, 36)))
				expect(expected.get(c).equals(new Snapshot(backward.tile(c.x(), c.z()), backward.foundation(c.x(), c.z()))), "eviction changed result");
		}
		expect(stairs > 20 && platforms > 100 && upperPlatforms > 20 && upperSupported > upperPlatforms && reduced > 100,
			"insufficient stair/platform/floor-two/support/p6 coverage");
		expect(upperSizes.contains(1) && upperSizes.stream().anyMatch(n -> n >= 12) && upperSizes.size() >= 10, "floor two lacks configured 1..15 variation " + upperSizes);
		int familyTotal = Arrays.stream(familyTotals).sum();
		for (int count : familyTotals) expect(Math.abs(count / (double) familyTotal - 1.0 / 3) < .035, "pillar families must divide standard locations equally " + Arrays.toString(familyTotals));
		expect(Math.abs(authoredCopies[0] / (double) familyTotals[0] - authoredCopies[2] / (double) familyTotals[2]) < .08,
			"sparse P3 and P8 must use one authored copy per arm");
		expect(authoredCopies[1] / (double) familyTotals[1] > authoredCopies[0] / (double) familyTotals[0] * 1.8,
			"dense P7 must retain more columns than sparse P3");
		expect(familiesByModule.keySet().equals(Set.of("bridge", "corner", "crossroads", "dead_end", "stairs", "three_way_crossroads")), "missing per-module family coverage");
		for (var entry : familiesByModule.entrySet()) {
			int[] n = entry.getValue(); int total = Arrays.stream(n).sum();
			for (int count : n) expect(Math.abs(count / (double) total - 1.0 / 3) < (entry.getKey().equals("stairs") ? .18 : .09), "family depends on layout type: " + entry.getKey() + " " + Arrays.toString(n));
			System.out.println("Families 3/7/8 by module " + entry.getKey() + "=" + Arrays.toString(n));
		}
		expect(inside == 0, "pillars_2 must remain disabled");
		expect((double) same / adjacent > .85, "families do not cluster");
		expect(foundationKinds.size() == 6, "missing foundation coverage " + foundationKinds);
		checkChances(config);
		checkNoCascade(config);
		checkSmallerClusters(config);
		checkDisconnectedReduction(config);
		checkInfection();
		renderPlan(BiomeChecks.config()); // The preview must show shipped spacing/biomes, not the legacy probability fixture.
		System.out.println("PASS: " + cells + " planned cells, " + seams + " reciprocal seams, " + stairs + " stairs, " + platforms
			+ " platforms (" + upperPlatforms + " upper), floor-two sizes=" + new TreeSet<>(upperSizes) + ", " + reduced + " shapes recalculated after pillars_6; 7 seeds, reverse order and cache eviction.");
		System.out.println("Families 3/7/8=" + Arrays.toString(familyTotals) + "; adjacent matching=" + same + "/" + adjacent + "; interior supports/none=" + inside + "/" + bare);
		System.out.println("Actual authored copies 3/7/8=" + Arrays.toString(authoredCopies));
	}

	private static void checkChances(NetherMegaConfig c) {
		var noSpread = new NetherMegaConfig(c.layout(), new NetherMegaConfig.Platforms(c.platforms().chanceByModule(), .05, 0, 0, 4, 64), c.foundations());
		var p = new NetherMegaPlanner(123, noSpread.withoutBiomes().withoutPlatformSpacing());
		int cross = 0, crossPlatforms = 0, other = 0, otherPlatforms = 0;
		for (int z = -90; z < 90; z++) for (int x = -90; x < 90; x++) {
			var t = p.tile(x, z); if (t == null) continue;
			if (t.mask() == 15) { cross++; if (t.platform()) crossPlatforms++; }
			else { other++; if (t.platform()) otherPlatforms++; }
		}
		expect(Math.abs((double) crossPlatforms / cross - .25) < .035, "crossroads 25% seed rate");
		expect(Math.abs((double) otherPlatforms / other - .05) < .009, "other 5% seed rate");
		for (double chance : new double[]{0, 1}) {
			var config = new NetherMegaConfig(c.layout(), new NetherMegaConfig.Platforms(Map.of(), chance, 1, 1, 4, 64), c.foundations());
			var forced = new NetherMegaPlanner(123, config.withoutBiomes().withoutPlatformSpacing());
			int active = 0, platforms = 0;
			for (int z = -15; z <= 15; z++) for (int x = -15; x <= 15; x++) {
				var t = forced.tile(x, z); if (t != null) { active++; if (t.platform()) platforms++; if (chance == 0) expect(!t.platform(), "0% platform selection"); }
			}
			if (chance == 1) expect(platforms > 0, "100% seeds produced no platforms after diagonal cleanup");
		}
		// All slots occupied and all platform: closed cycles must survive even at 100% P6 replacement.
		var full = new NetherMegaConfig(new NetherMegaConfig.Layout(0, 0, 0, 0, 0, 0, 0, 1),
			new NetherMegaConfig.Platforms(Map.of(), 1, 1, 1, 4, 64), new NetherMegaConfig.Foundations(0, .5, 8, .97, 1, 1, true));
		var filled = new NetherMegaPlanner(123, full.withoutBiomes().withoutPlatformSpacing());
		for (int z = -15; z <= 15; z++) for (int x = -15; x <= 15; x++) expect(filled.foundation(x, z).solidMask() == 15, "full solid cycle pruned");
		System.out.println("Seed rates without infection: crossroads=" + crossPlatforms + "/" + cross + ", other=" + otherPlatforms + "/" + other);
	}

	private static void renderPlan(NetherMegaConfig config) throws Exception {
		var p = new NetherMegaPlanner(1, config);
		BufferedImage image = new BufferedImage(864, 864, BufferedImage.TYPE_INT_RGB); Graphics2D g = image.createGraphics();
		g.setColor(new Color(24, 28, 36)); g.fillRect(0, 0, 864, 864);
		for (int z = -36; z < 36; z++) for (int x = -36; x < 36; x++) {
			var t = p.tile(x, z); if (t == null) continue;
			var f = p.foundation(x, z);
			g.setColor(t.platform() ? new Color(181, 81, 62) : t.floorY() == 58 ? new Color(92, 174, 230) : new Color(106, 116, 136));
			int xx = (x + 36) * 12, zz = (z + 36) * 12;
			if (t.platform()) g.fillRect(xx, zz, 12, 12);
			else { g.fillRect(xx + 4, zz + 4, 4, 4); if ((t.mask() & 1) != 0) g.fillRect(xx + 4, zz, 4, 6); if ((t.mask() & 2) != 0) g.fillRect(xx + 6, zz + 4, 6, 4); if ((t.mask() & 4) != 0) g.fillRect(xx + 4, zz + 6, 4, 6); if ((t.mask() & 8) != 0) g.fillRect(xx, zz + 4, 6, 4); }
			if (f != null) { g.setColor(isP6(f) ? Color.YELLOW : f.template().equals(pillar(3)) ? new Color(63, 215, 148) : f.template().equals(pillar(7)) ? new Color(224, 105, 208) : f.template().equals(pillar(8)) ? new Color(241, 166, 67) : new Color(213, 202, 170)); g.fillRect(xx + 5, zz + 5, 2, 2); }
			if (t.low() != null) { g.setColor(Color.WHITE); g.drawRect(xx + 3, zz + 3, 5, 5); }
		}
		g.dispose(); ImageIO.write(image, "png", Path.of("planner-map.png").toFile());
	}

	private static void checkInfection() {
		var layout = new NetherMegaConfig.Layout(0, 0, 0, 0, 0, 0, 0, 0);
		var base = new NetherMegaConfig(layout, new NetherMegaConfig.Platforms(Map.of(), .003, 0, 0, 4, 2), NetherMegaConfig.Foundations.DEFAULT);
		var growth = new NetherMegaConfig(layout, new NetherMegaConfig.Platforms(Map.of(), .003, .40, .55, 4, 2), NetherMegaConfig.Foundations.DEFAULT);
		var roots = new NetherMegaPlanner(901, base.withoutBiomes().withoutPlatformSpacing()); var chains = new NetherMegaPlanner(901, growth.withoutBiomes().withoutPlatformSpacing());
		int trials = 0, first = 0, second = 0;
		for (int region = -1000; region < 1000; region++) {
			int seeds = 0; NetherMegaPlanner.Cell root = null;
			for (int z = 0; z < 12; z++) for (int x = region * 12; x < region * 12 + 12; x++) {
				if (roots.tile(x, z).platform()) { seeds++; root = new NetherMegaPlanner.Cell(x, z); }
			}
			if (seeds != 1) continue;
			Set<NetherMegaPlanner.Cell> converted = new HashSet<>();
			for (int z = 0; z < 12; z++) for (int x = region * 12; x < region * 12 + 12; x++)
				if (chains.tile(x, z).platform()) converted.add(new NetherMegaPlanner.Cell(x, z));
			expect(converted.size() >= 1 && converted.size() <= 3 && converted.contains(root), "seed/growth cap");
			// With one seed, every converted cell must belong to its one-neighbour chain.
			Set<NetherMegaPlanner.Cell> reached = new HashSet<>(); ArrayDeque<NetherMegaPlanner.Cell> queue = new ArrayDeque<>(); queue.add(root);
			while (!queue.isEmpty()) { var c = queue.removeFirst(); if (!reached.add(c)) continue;
				for (Direction side : SIDES) { var n = c.neighbour(side); if (converted.contains(n) && !reached.contains(n)) queue.add(n); }
			}
			expect(reached.equals(converted), "infection jumped a cell");
			trials++; if (converted.size() > 1) first++; if (converted.size() > 2) second++;
		}
		expect(trials > 400 && Math.abs((double) first / trials - .40) < .06, "40% first infection");
		expect(Math.abs((double) second / first - .55) < .08, "55% continued infection");
		System.out.println("Infection in single-seed regions: first=" + first + "/" + trials + ", continued=" + second + "/" + first);
	}

	private static void checkNoCascade(NetherMegaConfig config) {
		var forced = new NetherMegaConfig.Foundations(0, .5, 8, .97, 1, 1, true);
		// Five cells in a line: replace the ORIGINAL ends only. Their neighbours
		// become solid dead ends, never new P6; the middle remains solid_bridge.
		boolean[] stays = new boolean[5];
		for (int i = 0; i < 5; i++) stays[i] = NetherMegaPlanner.keepsSolid(i == 0 || i == 4 ? 1 : 2, 0, 0, forced);
		expect(Arrays.equals(stays, new boolean[]{false, true, true, true, false}), "chain replacement cascaded");
		expect(NetherMegaPlanner.keepsSolid(2, 0, 0, forced), "bridge cannot get another replacement roll");
		expect(!NetherMegaPlanner.keepsSolid(0, 0, 0, forced), "original isolated P6 roll");
		var planner = new NetherMegaPlanner(1, new NetherMegaConfig(config.layout(), config.platforms(), forced).withoutBiomes().withoutPlatformSpacing());
		int newlyExposed = 0;
		for (int z = -60; z < 60; z++) for (int x = -60; x < 60; x++) {
			var tile = planner.tile(x, z); if (tile == null || !tile.platform()) continue;
			int raw = 0;
			for (Direction d : SIDES) { var n = planner.tile(x + d.getStepX(), z + d.getStepZ()); if (n != null && n.platform() && n.floorY() == tile.floorY()) raw++; }
			var f = planner.foundation(x, z);
			int pair = planner.platformPairMask(new NetherMegaPlanner.Cell(x, z));
			expect(isP6(f) == (raw <= 1 && pair == 0), "single-pass P6 decision under forced 100% rolls");
			if (pair != 0) expect(f.template().equals(solidId(pair)) && f.solidMask() == pair, "pair must have two solid dead ends even at 100% P6");
			if (raw >= 2 && Integer.bitCount(f.solidMask()) <= 1) newlyExposed++;
		}
		expect(newlyExposed > 20, "no newly exposed endpoints tested");
		System.out.println("PASS: " + newlyExposed + " newly exposed dead ends/isolated cells resist cascading P6 replacement even at 100%.");
	}

	private static void checkSmallerClusters(NetherMegaConfig c) {
		var old = new NetherMegaPlanner(1, new NetherMegaConfig(c.layout(),
			new NetherMegaConfig.Platforms(c.platforms().chanceByModule(), .05, .70, .90, 4, 64), c.foundations()).withoutBiomes().withoutPlatformSpacing());
		var current = new NetherMegaPlanner(1, c);
		int before = 0, after = 0;
		for (int z = -90; z < 90; z++) for (int x = -90; x < 90; x++) {
			var a = old.tile(x, z); var b = current.tile(x, z);
			if (a != null && a.platform()) before++; if (b != null && b.platform()) after++;
		}
		expect(after < before * .75, "platform coverage was not substantially reduced");
		System.out.println("Platform-covered cells on seed 1: " + before + " -> " + after);
	}
	private static void checkDisconnectedReduction(NetherMegaConfig c) {
		var l = c.layout();
		expect(l.emptyCluster() == .12 && l.emptyHorizontal() == .04 && l.emptyVertical() == .04 && l.emptySector() == .08,
			"shipped global gap rates must remain reduced");
		var off = new NetherMegaConfig.Layout(l.maxEmptyCells(), l.emptyCluster(), l.emptyHorizontal(), l.emptyVertical(), l.emptySector(),
			l.emptyCellCluster(), l.emptyCellLine(), l.stairs(), l.floorTwoMinModules(), l.floorTwoMaxModules(), 0);
		var on = new NetherMegaConfig.Layout(l.maxEmptyCells(), l.emptyCluster(), l.emptyHorizontal(), l.emptyVertical(), l.emptySector(),
			l.emptyCellCluster(), l.emptyCellLine(), l.stairs(), l.floorTwoMinModules(), l.floorTwoMaxModules(), 1);
		int splitWithout = 0, splitWith = 0;
		for (int z = -40; z < 40; z++) for (int x = -40; x < 40; x++) {
			if (components(NetherMegaStructure.createLayout(17, x, z, off, 0, null).active()) > 1) splitWithout++;
			if (components(NetherMegaStructure.createLayout(17, x, z, on, 0, null).active()) > 1) splitWith++;
		}
		expect(splitWithout > 100 && splitWith == 0, "local reconnection did not eliminate selected disconnected sector fragments " + splitWithout + " -> " + splitWith);
		System.out.println("Disconnected 3x3 layouts with forced reconnection: " + splitWithout + " -> " + splitWith + ".");
	}
	private static int components(boolean[][] active) {
		boolean[][] seen = new boolean[3][3]; int result = 0;
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if (active[z][x] && !seen[z][x]) {
			result++; ArrayDeque<NetherMegaPlanner.Cell> queue = new ArrayDeque<>(); queue.add(new NetherMegaPlanner.Cell(x, z)); seen[z][x] = true;
			while (!queue.isEmpty()) {
				var cell = queue.removeFirst();
				for (Direction d : SIDES) {
					var n = cell.neighbour(d);
					if (n.x() >= 0 && n.x() < 3 && n.z() >= 0 && n.z() < 3 && active[n.z()][n.x()] && !seen[n.z()][n.x()]) {
						seen[n.z()][n.x()] = true; queue.add(n);
					}
				}
			}
		}
		return result;
	}
	static ResourceLocation solidId(int mask) { return mask == 0 ? NetherMegaPlanner.base("pillars_4/pillars_4") : NetherMegaSolids.FULL; }
	private static ResourceLocation pillar(int n) { return NetherMegaPlanner.base("pillars_" + n + "/pillars_" + n); }
	private static boolean isP6(NetherMegaPlanner.Foundation f) { return f != null && f.template().equals(pillar(6)); }
	static int height(NetherMegaPlanner.Tile t, Direction side) { return t.floorY() + (t.low() != null && side != t.low() ? 12 : 0); }
	private record Snapshot(NetherMegaPlanner.Tile tile, NetherMegaPlanner.Foundation foundation) {}
}
