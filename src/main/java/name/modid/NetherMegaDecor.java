package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;

import java.util.*;

/** Context-aware decor slots. Each result is an ordinary saved structure piece,
 * so chosen variants survive reload without mutable random state. */
final class NetherMegaDecor {
	/** Main decor owns one module slot; subordinate decor may coexist with it.
	 * Exclusive room ownership (crystal tower) is a separate, stronger rule.
	 * Existing placement frequencies are deliberately unchanged. */
	enum Role { MAIN, SUBORDINATE }
	record Definition(Role role, boolean exclusiveRoom) {}
	static final Definition CRYSTAL_TOWER = new Definition(Role.MAIN, true);
	static final Definition CHEST = new Definition(Role.SUBORDINATE, false);
	/** Explicit opt-in; future decor is intact unless registered here. */
	static boolean erodes(ResourceLocation template) {
		return Set.of("doorway_tall_1", "doorway_tall_2", "doorway_small_1", "doorway_small_2").stream()
			.anyMatch(name -> template.getPath().equals("nether_megastructure/decor/" + name));
	}
	private static final String OLD_CITY = "old_city";
	private static final Map<String, Double> BRIDGE = Map.of("thick_columns", 1.0, "colonnade", 1.0, "benches", 1.0);
	private static final List<Double> RUIN = List.of(20.0, 18.0, 17.0, 16.0, 15.0, 14.0);
	record Settings(double oldCityBridgeChance, Map<String, Double> oldCityBridgeWeights,
		double oldCityPeakChance, List<Double> colonnadeColumnWeights, NetherMegaCrystalTowers.Settings crystalTowers) {
		static final Settings DEFAULT = new Settings(.30, BRIDGE, .20, RUIN, NetherMegaCrystalTowers.Settings.DEFAULT);
		Settings(double bridgeChance, Map<String, Double> weights, double peakChance, List<Double> columns) {
			this(bridgeChance, weights, peakChance, columns, NetherMegaCrystalTowers.Settings.DEFAULT);
		}
		Settings { oldCityBridgeWeights = Collections.unmodifiableMap(new TreeMap<>(oldCityBridgeWeights)); colonnadeColumnWeights = List.copyOf(colonnadeColumnWeights); }
		static final Codec<Settings> CODEC = RecordCodecBuilder.<Settings>create(i -> i.group(
			Codec.doubleRange(0, 1).optionalFieldOf("old_city_bridge_chance", .30).forGetter(Settings::oldCityBridgeChance),
			Codec.unboundedMap(Codec.STRING, Codec.doubleRange(0, 1000)).optionalFieldOf("old_city_bridge_weights", BRIDGE).forGetter(Settings::oldCityBridgeWeights),
			Codec.doubleRange(0, 1).optionalFieldOf("old_city_peak_chance", .20).forGetter(Settings::oldCityPeakChance),
			Codec.doubleRange(0, 1000).listOf().optionalFieldOf("colonnade_column_weights", RUIN).forGetter(Settings::colonnadeColumnWeights),
			NetherMegaCrystalTowers.Settings.CODEC.optionalFieldOf("crystal_towers", NetherMegaCrystalTowers.Settings.DEFAULT).forGetter(Settings::crystalTowers)
		).apply(i, Settings::new)).validate(s -> s.oldCityBridgeWeights.keySet().equals(BRIDGE.keySet())
			&& s.oldCityBridgeWeights.values().stream().mapToDouble(Double::doubleValue).sum() > 0
			&& s.colonnadeColumnWeights.size() == 6 && s.colonnadeColumnWeights.stream().mapToDouble(Double::doubleValue).sum() > 0
			? DataResult.success(s) : DataResult.error(() -> "Decor requires thick_columns/colonnade/benches weights and six positive-total column weights"));
	}
	record Variant(String kind, long seed) {
		CompoundTag save() { CompoundTag tag = new CompoundTag(); tag.putString("Kind", kind); tag.putLong("Seed", seed); return tag; }
		static Variant load(CompoundTag tag) { return new Variant(tag.getString("Kind"), tag.getLong("Seed")); }
	}
	record Placement(ResourceLocation template, BlockPos localOrigin, Rotation rotation, Variant variant) {
		Placement(ResourceLocation template, BlockPos localOrigin, Rotation rotation) { this(template, localOrigin, rotation, null); }
	}

	static List<Placement> placements(long seed, NetherMegaPlanner planner, int x, int z,
		NetherMegaPlanner.Tile tile, NetherMegaArchitecture.Spec architecture, Settings settings) {
		List<Placement> result = new ArrayList<>();
		addDoorways(seed, planner, x, z, tile, architecture, result);
		if (tile.biome().equals(OLD_CITY)) addOldCity(seed, planner, x, z, tile, settings, result);
		return List.copyOf(result);
	}

	/** Boundary slot: closed_1 owns tall, closed_2 owns small. A 1/2 pair is
	 * forced to variant 2 on both sides; every other transition chooses 1/2. */
	private static void addDoorways(long seed, NetherMegaPlanner planner, int x, int z,
		NetherMegaPlanner.Tile tile, NetherMegaArchitecture.Spec architecture, List<Placement> result) {
		if (tile.narrow() || architecture == null || !(architecture.set().equals("closed_1") || architecture.set().equals("closed_2"))) return;
		for (int side = 0; side < NetherMegaPlanner.SIDES.length; side++) {
			if ((tile.mask() & 1 << side) == 0) continue;
			Direction direction = NetherMegaPlanner.SIDES[side];
			int nx = x + direction.getStepX(), nz = z + direction.getStepZ();
			var nextTile = planner.tile(nx, nz);
			if (nextTile == null || (nextTile.mask() & 1 << ((side + 2) % 4)) == 0) continue;
			var neighbour = planner.architecture(nx, nz);
			boolean biomeBoundary = !tile.biome().equals(nextTile.biome());
			if (!biomeBoundary && (neighbour == null || neighbour.set().equals(architecture.set()))) continue;
			boolean closedPair = neighbour != null && (architecture.set().equals("closed_1") && neighbour.set().equals("closed_2")
				|| architecture.set().equals("closed_2") && neighbour.set().equals("closed_1"));
			int variant = closedPair ? 2 : 1 + (int) (roll(seed ^ 0x444F4F5257415956L, x * 4 + side, z) * 2);
			String height = architecture.set().equals("closed_1") ? "tall" : "small";
			Rotation rotation = NetherMegaStructure.rotationForPorts(1, 1 << side);
			int rise=tile.low()!=null && NetherMegaPlanner.SIDES[side]==tile.low().getOpposite() ? 12 : 0;
			result.add(new Placement(decor("doorway_" + height + "_" + variant),
				NetherMegaStructure.rotateCellOrigin(new BlockPos(21, rise, 0), rotation), rotation));
		}
	}

	private static void addOldCity(long seed, NetherMegaPlanner planner, int x, int z, NetherMegaPlanner.Tile tile, Settings settings, List<Placement> result) {
		Rotation rotation = NetherMegaStructure.rotationForMask(tile.mask(), null);
		if (tile.moduleName().equals("bridge")) {
			double total = settings.oldCityBridgeWeights.values().stream().mapToDouble(Double::doubleValue).sum();
			double thickMarginal = settings.oldCityBridgeChance * settings.oldCityBridgeWeights.getOrDefault("thick_columns", 0.0) / total;
			if (thickCluster(seed, x, z, tile, thickMarginal)) {
				BlockPos origin = NetherMegaStructure.rotateCellOrigin(new BlockPos(21, 1, 0), rotation);
				result.add(new Placement(architecture("bridge_small/thick_columns"), origin, rotation,
					new Variant("thick_columns_holes", NetherMegaStructure.mix(seed ^ 0x544849434B484F4CL, x, z))));
				return;
			}
			double remaining = thickMarginal >= 1 ? 0 : (settings.oldCityBridgeChance - thickMarginal) / (1 - thickMarginal);
			if (roll(seed ^ 0x4F4C444349545942L, x, z) >= remaining) return;
			Map<String, Double> alternatives = new TreeMap<>(settings.oldCityBridgeWeights); alternatives.remove("thick_columns");
			if (alternatives.values().stream().mapToDouble(Double::doubleValue).sum() <= 0) return;
			String choice = choose(alternatives, roll(seed ^ 0x4F4C444349545943L, x, z));
			switch (choice) {
				case "colonnade" -> addColonnade(seed, x, z, settings, rotation, result);
				case "benches" -> addBenches(seed, x, z, rotation, result);
				default -> throw new IllegalStateException("Unknown old-city bridge decor " + choice);
			}
		}
		if ((tile.moduleName().equals("corner") || tile.moduleName().equals("crossroads") || tile.moduleName().equals("three_way_crossroads"))
			&& roll(seed ^ 0x4F4C444349545950L, x, z) < settings.oldCityPeakChance)
			add(result, decor("peak"), new BlockPos(23, 0, 23), rotation);
	}
	private static boolean thickCluster(long seed, int x, int z, NetherMegaPlanner.Tile tile, double marginal) {
		if (marginal <= 0) return false;
		boolean northSouth = tile.mask() == 5; int axis = northSouth ? z : x, line = northSouth ? x : z;
		int offset = (int) (roll(seed ^ 0x544849434B4F4646L, line, northSouth ? 1 : 0) * 4);
		int block = Math.floorDiv(axis + offset, 4), within = Math.floorMod(axis + offset, 4);
		double activation = Math.min(1, marginal * 2); // E[length 1..3] / four-cell block = 1/2.
		if (roll(seed ^ 0x544849434B434C55L, line, block * 2 + (northSouth ? 1 : 0)) >= activation) return false;
		int length = 1 + (int) (roll(seed ^ 0x544849434B4C454EL, line, block * 2 + (northSouth ? 1 : 0)) * 3);
		return within < length;
	}

	private static void addColonnade(long seed, int x, int z, Settings settings, Rotation rotation, List<Placement> result) {
		int intact = 0;
		for (int column = 0; column < 7; column++) {
			int variant = choose(settings.colonnadeColumnWeights, roll(seed ^ 0x434F4C4F4E4E4144L, x * 7 + column, z)) + 1;
			if (variant <= 2) intact++;
			add(result, decor("colonnade/column_" + variant), new BlockPos(22, 1, 1 + column * 7), rotation);
		}
		if (intact >= 4) add(result, decor("colonnade/beam"), new BlockPos(22, 20, 0), rotation);
	}

	private static void addBenches(long seed, int x, int z, Rotation rotation, List<Placement> result) {
		int variant = 1 + (int) (roll(seed ^ 0x42454E43485F5459L, x, z) * 4);
		ResourceLocation id = decor("benches/bench_" + variant);
		for (int localZ : new int[]{3, 15, 27, 39}) add(result, id, new BlockPos(23, 1, localZ), rotation);
	}

	private static void add(List<Placement> result, ResourceLocation id, BlockPos canonical, Rotation rotation) {
		result.add(new Placement(id, NetherMegaStructure.rotateCellOrigin(canonical, rotation), rotation));
	}
	private static ResourceLocation decor(String path) { return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/decor/" + path); }
	private static ResourceLocation architecture(String path) { return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/architecture/" + path); }
	private static double roll(long salt, int x, int z) { return (NetherMegaStructure.mix(salt, x, z) >>> 11) * 0x1.0p-53; }
	private static String choose(Map<String, Double> weights, double roll) {
		double total = weights.values().stream().mapToDouble(Double::doubleValue).sum(), target = roll * total;
		for (var entry : weights.entrySet()) { target -= entry.getValue(); if (target < 0) return entry.getKey(); }
		throw new IllegalArgumentException("No positive decor weight");
	}
	private static int choose(List<Double> weights, double roll) {
		double total = weights.stream().mapToDouble(Double::doubleValue).sum(), target = roll * total;
		for (int i = 0; i < weights.size(); i++) { target -= weights.get(i); if (target < 0) return i; }
		throw new IllegalArgumentException("No positive column weight");
	}
}
