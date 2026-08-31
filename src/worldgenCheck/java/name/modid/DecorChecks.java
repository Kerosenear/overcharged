package name.modid;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Blocks;
import java.util.*;
import static name.modid.WorldGenerationChecks.*;

final class DecorChecks {
	static void run() throws Exception {
		var config = BiomeChecks.config(); var settings = config.decor();
		expect(settings.equals(NetherMegaDecor.Settings.DEFAULT), "shipped decor defaults");
		for (String invalid : List.of(
			"{\"old_city_bridge_weights\":{\"colonnade\":1}}",
			"{\"old_city_bridge_weights\":{\"thick_columns\":0,\"colonnade\":0,\"benches\":0}}",
			"{\"colonnade_column_weights\":[1,2]}",
			"{\"colonnade_column_weights\":[0,0,0,0,0,0]}"))
			expect(NetherMegaDecor.Settings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(invalid)).error().isPresent(), "invalid decor settings accepted");
		expect(settings.colonnadeColumnWeights().equals(List.of(20.0, 18.0, 17.0, 16.0, 15.0, 14.0)),
			"colonnade weights must target roughly one beam in four");

		var planner = new NetherMegaPlanner(1, config);
		int expectedDoorways = 0, actualDoorways = 0, closedPairs = 0, variant1 = 0, variant2 = 0, biomeDoorways = 0;
		Map<NetherMegaPlanner.Cell, List<NetherMegaDecor.Placement>> snapshot = new LinkedHashMap<>();
		for (int z = -72; z <= 72; z++) for (int x = -72; x <= 72; x++) {
			var tile = planner.tile(x, z); if (tile == null) continue;
			var architecture = planner.architecture(x, z);
			var placements = NetherMegaDecor.placements(1, planner, x, z, tile, architecture, settings);
			snapshot.put(new NetherMegaPlanner.Cell(x, z), placements);
			for (var placement : placements) {
				checkInsideCell(placement);
				if (!placement.template().getPath().contains("/doorway_")) continue;
				actualDoorways++;
				if (placement.template().getPath().endsWith("_1")) variant1++; else variant2++;
			}
			if (tile.narrow()) expect(placements.isEmpty(), "formal narrow architecture emitted a phantom doorway");
			if (tile.narrow() || architecture == null || !(architecture.set().equals("closed_1") || architecture.set().equals("closed_2"))) continue;
			for (int side = 0; side < SIDES.length; side++) {
				if ((tile.mask() & 1 << side) == 0) continue;
				Direction direction = SIDES[side];
				var neighbour = planner.architecture(x + direction.getStepX(), z + direction.getStepZ());
				var nextTile = planner.tile(x + direction.getStepX(), z + direction.getStepZ());
				if (nextTile == null || (nextTile.mask() & 1 << ((side+2)%4)) == 0) continue;
				boolean boundary = !tile.biome().equals(nextTile.biome());
				if (!boundary && (neighbour == null || neighbour.set().equals(architecture.set()))) continue;
				if (boundary) biomeDoorways++;
				expectedDoorways++;
				boolean pair = neighbour != null && !architecture.set().equals(neighbour.set()) && Set.of(architecture.set(), neighbour.set()).equals(Set.of("closed_1", "closed_2"));
				if (pair) {
					closedPairs++;
					Rotation rotation = NetherMegaStructure.rotationForPorts(1, 1 << side);
					String height = architecture.set().equals("closed_1") ? "tall" : "small";
					var expected = ResourceIds.decor("doorway_" + height + "_2");
					expect(placements.stream().anyMatch(p -> p.template().equals(expected) && p.rotation() == rotation), "closed_1/closed_2 used doorway variant 1");
				}
			}
		}
		expect(actualDoorways == expectedDoorways && biomeDoorways > 0 && closedPairs > 20 && variant1 > 20 && variant2 > 20,
			"doorway boundary/variant coverage actual/expected=" + actualDoorways + "/" + expectedDoorways + ", pairs=" + closedPairs + ", variants=" + variant1 + "/" + variant2);
		var reverse = new NetherMegaPlanner(1, config); var cells = new ArrayList<>(snapshot.keySet()); Collections.reverse(cells);
		for (var cell : cells) {
			var tile = reverse.tile(cell.x(), cell.z());
			expect(snapshot.get(cell).equals(NetherMegaDecor.placements(1, reverse, cell.x(), cell.z(), tile,
				reverse.architecture(cell.x(), cell.z()), settings)), "decor depends on query order");
		}

		int bridges = 0, decoratedBridges = 0, thick = 0, colonnades = 0, benches = 0, beams = 0, thickLongRuns = 0;
		int peakEligible = 0, peaks = 0; int[] ruins = new int[6];
		Set<NetherMegaPlanner.Cell> thickCells = new HashSet<>();
		for (int z = -192; z <= 192; z++) for (int x = -192; x <= 192; x++) {
			var tile = planner.tile(x, z); if (tile == null || !tile.biome().equals("old_city")) continue;
			expect(planner.architecture(x, z) == null, "old_city regular architecture");
			var placements = NetherMegaDecor.placements(1, planner, x, z, tile, null, settings);
			for (var placement : placements) checkInsideCell(placement);
			if (tile.moduleName().equals("bridge")) {
				bridges++; if (placements.isEmpty()) continue; decoratedBridges++;
				long thickCount = placements.stream().filter(p -> p.template().getPath().endsWith("/thick_columns")).count();
				long benchCount = placements.stream().filter(p -> p.template().getPath().contains("/benches/bench_")).count();
				long columnCount = placements.stream().filter(p -> p.template().getPath().contains("/colonnade/column_")).count();
				expect((thickCount > 0 ? 1 : 0) + (benchCount > 0 ? 1 : 0) + (columnCount > 0 ? 1 : 0) == 1, "mixed old_city bridge decor categories");
				if (thickCount > 0) {
					expect(placements.size() == 1 && thickCount == 1 && placements.get(0).localOrigin().getY() == 1, "thick_columns multiplicity/height");
					checkThickHoles(placements.get(0)); thickCells.add(new NetherMegaPlanner.Cell(x, z)); thick++;
				}
				if (benchCount > 0) {
					expect(placements.size() == 4 && benchCount == 4 && placements.stream().map(NetherMegaDecor.Placement::template).distinct().count() == 1, "benches must be four matching variants"); benches++;
					if (tile.mask() == 5) {
						var ordered = placements.stream().map(NetherMegaDecor.Placement::localOrigin)
							.sorted(Comparator.comparingInt(BlockPos::getZ)).toList();
						expect(ordered.stream().allMatch(p -> p.getX() == 23 && p.getY() == 1)
							&& ordered.stream().map(BlockPos::getZ).toList().equals(List.of(3, 15, 27, 39)),
							"benches must be raised, centered and run lengthwise at equal intervals");
					}
				}
				if (columnCount > 0) {
					expect(columnCount == 7 && (placements.size() == 7 || placements.size() == 8), "colonnade must contain seven columns and optional beam");
					expect(placements.stream().filter(p -> p.template().getPath().contains("/colonnade/column_")).allMatch(p -> p.localOrigin().getY() == 1), "colonnade columns must be one block higher");
					expect(placements.stream().filter(p -> p.template().getPath().endsWith("/colonnade/beam")).allMatch(p -> p.localOrigin().getY() == 20), "colonnade beam must follow raised columns");
					int intact = 0;
					for (var placement : placements) for (int variant = 1; variant <= 6; variant++)
						if (placement.template().getPath().endsWith("/column_" + variant)) { ruins[variant - 1]++; if (variant <= 2) intact++; }
					boolean beam = placements.stream().anyMatch(p -> p.template().getPath().endsWith("/colonnade/beam"));
					expect(beam == (intact >= 4), "colonnade beam threshold"); if (beam) beams++; colonnades++;
				}
			} else if (tile.moduleName().equals("corner") || tile.moduleName().equals("crossroads") || tile.moduleName().equals("three_way_crossroads")) {
				peakEligible++; long count = placements.stream().filter(p -> p.template().getPath().endsWith("/decor/peak")).count();
				expect(count <= 1 && placements.size() == count, "peak on an ineligible/duplicated slot"); peaks += (int) count;
			} else expect(placements.isEmpty(), "old_city decor on unsupported module " + tile.moduleName());
		}
		Set<NetherMegaPlanner.Cell> measured = new HashSet<>();
		for (var cell : thickCells) if (measured.add(cell)) {
			var tile = planner.tile(cell.x(), cell.z()); Direction forward = tile.mask() == 5 ? Direction.SOUTH : Direction.EAST;
			var start = cell; while (thickCells.contains(start.neighbour(forward.getOpposite()))) start = start.neighbour(forward.getOpposite());
			int run = 0; for (var cursor = start; thickCells.contains(cursor); cursor = cursor.neighbour(forward)) { measured.add(cursor); run++; }
			expect(run >= 1 && run <= 3, "thick_columns run outside 1..3: " + run); if (run > 1) thickLongRuns++;
		}
		expect(Math.abs(decoratedBridges / (double) bridges - .30) < .025, "old_city bridge decor chance");
		expect(Math.abs(thick / (double) bridges - .10) < .02 && Math.abs(colonnades / (double) bridges - .10) < .02
			&& Math.abs(benches / (double) bridges - .10) < .02, "old_city alternatives changed marginal frequency");
		expect(Math.abs(peaks / (double) peakEligible - .20) < .025, "old_city peak chance");
		expect(Math.abs(beams / (double) colonnades - .25) < .04, "beam frequency must be roughly one colonnade in four");
		expect(thick > 100 && colonnades > 100 && benches > 100 && beams > 0 && thickLongRuns > 20,
			"old_city category/cluster coverage: " + thick + "/" + colonnades + "/" + benches + ", beams=" + beams + ", long runs=" + thickLongRuns);
		expect(Arrays.stream(ruins).allMatch(n -> n > 0) && ruins[0] > ruins[5],
			"colonnade must cover every decay variant with intact columns still more common than the most ruined " + Arrays.toString(ruins));
		System.out.println("PASS: doorway slots=" + actualDoorways + " (closed pairs=" + closedPairs + ", variants=" + variant1 + "/" + variant2
			+ "); old_city bridges=" + decoratedBridges + "/" + bridges + " categories=" + thick + "/" + colonnades + "/" + benches
			+ ", beams=" + beams + ", ruins=" + Arrays.toString(ruins) + ", peaks=" + peaks + "/" + peakEligible + ".");
	}
	private static void checkThickHoles(NetherMegaDecor.Placement placement) throws Exception {
		var map = ArchitectureChecks.blocks(NetherMegaDecorGeometry.template(load(placement.template()), placement.variant()));
		for (int start : new int[]{4, 13, 22, 31, 40}) {
			Set<BlockPos> air = new HashSet<>();
			for (int z = start; z < start + 3; z++) for (int y = 0; y < 16; y++) for (int x = 0; x < 6; x++)
				if (map.getOrDefault(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState()).isAir()) air.add(new BlockPos(x, y, z));
			expect(air.size() == 6, "thick column must contain one 1x2x3 hole");
			int minX = air.stream().mapToInt(BlockPos::getX).min().orElseThrow(), maxX = air.stream().mapToInt(BlockPos::getX).max().orElseThrow();
			int minY = air.stream().mapToInt(BlockPos::getY).min().orElseThrow(), maxY = air.stream().mapToInt(BlockPos::getY).max().orElseThrow();
			int minZ = air.stream().mapToInt(BlockPos::getZ).min().orElseThrow(), maxZ = air.stream().mapToInt(BlockPos::getZ).max().orElseThrow();
			expect(minX == maxX && maxY - minY == 1 && minZ == start && maxZ == start + 2,
				"thick-column hole must pass through the full column");
		}
	}

	private static void checkInsideCell(NetherMegaDecor.Placement placement) throws Exception {
		var template = NetherMegaDecorGeometry.template(load(placement.template()), placement.variant()); int visible = 0;
		for (var block : NetherMegaSupports.blocks(template, true)) {
			if (block.state().isAir() || block.state().is(Blocks.STRUCTURE_VOID)) continue;
			BlockPos rotated = rotate(block.pos(), placement.rotation()).offset(placement.localOrigin()); visible++;
			expect(rotated.getX() >= 0 && rotated.getX() < 48 && rotated.getZ() >= 0 && rotated.getZ() < 48 && rotated.getY() >= 0,
				"decor escaped owner cell: " + placement + " -> " + rotated);
		}
		expect(visible > 0, "empty decor " + placement.template());
	}
	private static BlockPos rotate(BlockPos p, Rotation rotation) {
		return switch (rotation) {
			case NONE -> p;
			case CLOCKWISE_90 -> new BlockPos(-p.getZ(), p.getY(), p.getX());
			case CLOCKWISE_180 -> new BlockPos(-p.getX(), p.getY(), -p.getZ());
			case COUNTERCLOCKWISE_90 -> new BlockPos(p.getZ(), p.getY(), -p.getX());
		};
	}
	private static final class ResourceIds {
		static net.minecraft.resources.ResourceLocation decor(String path) {
			return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("overcharged", "nether_megastructure/decor/" + path);
		}
	}
}
