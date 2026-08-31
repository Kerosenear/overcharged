package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Set;

/** Data-pack settings, owned by the structure rather than mutable global random state. */
public record NetherMegaConfig(Layout layout, Platforms platforms, Foundations foundations, Cracks cracks, NetherMegaBiomes.Settings biomes, NetherMegaArchitecture.Settings architecture, NetherMegaDecor.Settings decor, NetherMegaRooms.Settings rooms, NetherMegaLoot.Settings loot, NetherMegaRemnants.Settings remnants) {
	private static final Codec<Double> CHANCE = Codec.doubleRange(0, 1);
	public static final NetherMegaConfig DEFAULT = new NetherMegaConfig(Layout.DEFAULT, Platforms.DEFAULT, Foundations.DEFAULT, Cracks.DEFAULT, NetherMegaBiomes.Settings.DEFAULT);
	public NetherMegaConfig(Layout layout, Platforms platforms, Foundations foundations) { this(layout, platforms, foundations, Cracks.DEFAULT); }
	public NetherMegaConfig(Layout layout, Platforms platforms, Foundations foundations, Cracks cracks) { this(layout, platforms, foundations, cracks, NetherMegaBiomes.Settings.DEFAULT); }
	public NetherMegaConfig(Layout layout, Platforms platforms, Foundations foundations, Cracks cracks, NetherMegaBiomes.Settings biomes) { this(layout, platforms, foundations, cracks, biomes, NetherMegaArchitecture.Settings.DEFAULT); }
	public NetherMegaConfig(Layout layout, Platforms platforms, Foundations foundations, Cracks cracks, NetherMegaBiomes.Settings biomes, NetherMegaArchitecture.Settings architecture) { this(layout, platforms, foundations, cracks, biomes, architecture, NetherMegaDecor.Settings.DEFAULT); }
	public NetherMegaConfig(Layout layout, Platforms platforms, Foundations foundations, Cracks cracks, NetherMegaBiomes.Settings biomes, NetherMegaArchitecture.Settings architecture, NetherMegaDecor.Settings decor) { this(layout, platforms, foundations, cracks, biomes, architecture, decor, NetherMegaRooms.Settings.DEFAULT); }
	public NetherMegaConfig(Layout layout, Platforms platforms, Foundations foundations, Cracks cracks, NetherMegaBiomes.Settings biomes, NetherMegaArchitecture.Settings architecture, NetherMegaDecor.Settings decor, NetherMegaRooms.Settings rooms) { this(layout, platforms, foundations, cracks, biomes, architecture, decor, rooms, NetherMegaLoot.Settings.DEFAULT, NetherMegaRemnants.Settings.DEFAULT); }
	NetherMegaConfig withoutBiomes() { return new NetherMegaConfig(layout, platforms, foundations, cracks, NetherMegaBiomes.Settings.DISABLED, architecture, decor, rooms, loot, remnants); }
	NetherMegaConfig withoutPlatformSpacing() { return new NetherMegaConfig(layout, platforms.withoutSpacing(), foundations, cracks, biomes, architecture, decor, rooms, loot, remnants); }
	public static final Codec<NetherMegaConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
		Layout.CODEC.optionalFieldOf("layout", Layout.DEFAULT).forGetter(NetherMegaConfig::layout),
		Platforms.CODEC.optionalFieldOf("platforms", Platforms.DEFAULT).forGetter(NetherMegaConfig::platforms),
		Foundations.CODEC.optionalFieldOf("foundations", Foundations.DEFAULT).forGetter(NetherMegaConfig::foundations),
		Cracks.CODEC.optionalFieldOf("cracks", Cracks.DEFAULT).forGetter(NetherMegaConfig::cracks),
		NetherMegaBiomes.Settings.CODEC.optionalFieldOf("biomes", NetherMegaBiomes.Settings.DEFAULT).forGetter(NetherMegaConfig::biomes),
		NetherMegaArchitecture.Settings.CODEC.optionalFieldOf("architecture", NetherMegaArchitecture.Settings.DEFAULT).forGetter(NetherMegaConfig::architecture),
		NetherMegaDecor.Settings.CODEC.optionalFieldOf("decor", NetherMegaDecor.Settings.DEFAULT).forGetter(NetherMegaConfig::decor),
		NetherMegaRooms.Settings.CODEC.optionalFieldOf("rooms", NetherMegaRooms.Settings.DEFAULT).forGetter(NetherMegaConfig::rooms),
		NetherMegaLoot.Settings.CODEC.optionalFieldOf("loot", NetherMegaLoot.Settings.DEFAULT).forGetter(NetherMegaConfig::loot),
		NetherMegaRemnants.Settings.CODEC.optionalFieldOf("remnants", NetherMegaRemnants.Settings.DEFAULT).forGetter(NetherMegaConfig::remnants)
	).apply(i, NetherMegaConfig::new));

	public record Layout(int maxEmptyCells, double emptyCluster, double emptyHorizontal, double emptyVertical,
		double emptySector, double emptyCellCluster, double emptyCellLine, double stairs, int floorTwoMinModules, int floorTwoMaxModules,
		double reconnectDisconnectedChance) {
		public static final Layout DEFAULT = new Layout(6, .12, .04, .04, .08, .65, .20, 1, 1, 15, .80);
		public Layout(int maxEmptyCells, double emptyCluster, double emptyHorizontal, double emptyVertical,
			double emptySector, double emptyCellCluster, double emptyCellLine, double stairs) {
			this(maxEmptyCells, emptyCluster, emptyHorizontal, emptyVertical, emptySector, emptyCellCluster, emptyCellLine, stairs, 1, 15, .80);
		}
		public Layout(int maxEmptyCells, double emptyCluster, double emptyHorizontal, double emptyVertical,
			double emptySector, double emptyCellCluster, double emptyCellLine, double stairs, int floorTwoMinModules, int floorTwoMaxModules) {
			this(maxEmptyCells, emptyCluster, emptyHorizontal, emptyVertical, emptySector, emptyCellCluster, emptyCellLine, stairs,
				floorTwoMinModules, floorTwoMaxModules, .80);
		}
		public static final Codec<Layout> CODEC = RecordCodecBuilder.<Layout>create(i -> i.group(
			Codec.intRange(0, 8).optionalFieldOf("max_empty_cells", 6).forGetter(Layout::maxEmptyCells),
			CHANCE.optionalFieldOf("empty_cluster_chance", .12).forGetter(Layout::emptyCluster),
			CHANCE.optionalFieldOf("empty_horizontal_band_chance", .04).forGetter(Layout::emptyHorizontal),
			CHANCE.optionalFieldOf("empty_vertical_band_chance", .04).forGetter(Layout::emptyVertical),
			CHANCE.optionalFieldOf("empty_sector_chance", .08).forGetter(Layout::emptySector),
			CHANCE.optionalFieldOf("empty_cell_cluster_chance", .65).forGetter(Layout::emptyCellCluster),
			CHANCE.optionalFieldOf("empty_cell_line_chance", .20).forGetter(Layout::emptyCellLine),
			CHANCE.optionalFieldOf("stairs_chance", 1.0).forGetter(Layout::stairs),
			Codec.intRange(1, 64).optionalFieldOf("floor_two_min_modules", 1).forGetter(Layout::floorTwoMinModules),
			Codec.intRange(1, 64).optionalFieldOf("floor_two_max_modules", 15).forGetter(Layout::floorTwoMaxModules),
			CHANCE.optionalFieldOf("reconnect_disconnected_chance", .80).forGetter(Layout::reconnectDisconnectedChance)
		).apply(i, Layout::new)).validate(value -> value.emptyCellCluster + value.emptyCellLine <= 1 && value.floorTwoMinModules <= value.floorTwoMaxModules
			? DataResult.success(value) : DataResult.error(() -> "Empty-cell probabilities must sum to <= 1 and floor-two minimum must not exceed maximum"));
	}

	public record Platforms(Map<String, Double> chanceByModule, double defaultChance, double firstSpread,
		double continuedSpread, int planningRegionSectors, int maxSpreadSteps, int clusterSeparationSectors, int nearbyClusterMaxModules) {
		public static final Platforms DEFAULT = new Platforms(Map.of("crossroads", .25), .05, .40, .55, 4, 64);
		public Platforms(Map<String, Double> chances, double chance, double first, double continued, int region, int steps) {
			this(chances, chance, first, continued, region, steps, 3, 2);
		}
		Platforms withoutSpacing() { return new Platforms(chanceByModule, defaultChance, firstSpread, continuedSpread, planningRegionSectors, maxSpreadSteps, 0, nearbyClusterMaxModules); }
		public Platforms { chanceByModule = Map.copyOf(chanceByModule); }
		public double chance(int mask) {
			String type = switch (Integer.bitCount(mask)) {
				case 1 -> "dead_end";
				case 2 -> mask == 5 || mask == 10 ? "bridge" : "corner";
				case 3 -> "three_way_crossroads";
				default -> "crossroads";
			};
			return chanceByModule.getOrDefault(type, defaultChance);
		}
		public static final Codec<Platforms> CODEC = RecordCodecBuilder.<Platforms>create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, CHANCE).optionalFieldOf("chance_by_module", Map.of("crossroads", .25)).forGetter(Platforms::chanceByModule),
			CHANCE.optionalFieldOf("default_chance", .05).forGetter(Platforms::defaultChance),
			CHANCE.optionalFieldOf("first_spread_chance", .40).forGetter(Platforms::firstSpread),
			CHANCE.optionalFieldOf("continued_spread_chance", .55).forGetter(Platforms::continuedSpread),
			Codec.intRange(1, 8).optionalFieldOf("planning_region_sectors", 4).forGetter(Platforms::planningRegionSectors),
			Codec.intRange(0, 256).optionalFieldOf("max_spread_steps", 64).forGetter(Platforms::maxSpreadSteps),
			Codec.intRange(0, 16).optionalFieldOf("cluster_separation_sectors", 3).forGetter(Platforms::clusterSeparationSectors),
			Codec.intRange(1, 16).optionalFieldOf("nearby_cluster_max_modules", 2).forGetter(Platforms::nearbyClusterMaxModules)
		).apply(i, Platforms::new)).validate(value -> Set.of("bridge", "corner", "dead_end", "three_way_crossroads", "crossroads").containsAll(value.chanceByModule.keySet())
			? DataResult.success(value) : DataResult.error(() -> "Unknown chance_by_module key; use bridge, corner, dead_end, three_way_crossroads or crossroads"));
	}

	public record Foundations(double interiorPillars, double pillars3, double pillars8, int familyRegionCells, double familyCohesion,
		double deadEndPillars6, double isolatedPillars6, boolean densePillars7, Set<String> alwaysSupportedModules, boolean densePillars3) {
		private static final Set<String> JUNCTIONS = Set.of("corner", "crossroads", "three_way_crossroads");
		public static final Foundations DEFAULT = new Foundations(0, 1.0 / 3.0, 1.0 / 3.0, 8, 1, .5, .5, true, JUNCTIONS, false);
		public Foundations { alwaysSupportedModules = Set.copyOf(alwaysSupportedModules); }
		public Foundations(double interior, double p3, int span, double cohesion, double dead, double isolated, boolean dense) {
			this(interior, p3, (1 - p3) / 2, span, cohesion, dead, isolated, dense, JUNCTIONS, false);
		}
		public static final Codec<Foundations> CODEC = RecordCodecBuilder.<Foundations>create(i -> i.group(
			CHANCE.optionalFieldOf("interior_pillars_chance", 0.0).forGetter(Foundations::interiorPillars),
			CHANCE.optionalFieldOf("pillars_3_weight", 1.0 / 3.0).forGetter(Foundations::pillars3),
			CHANCE.optionalFieldOf("pillars_8_weight", 1.0 / 3.0).forGetter(Foundations::pillars8),
			Codec.intRange(1, 128).optionalFieldOf("family_region_cells", 8).forGetter(Foundations::familyRegionCells),
			CHANCE.optionalFieldOf("family_cohesion", 1.0).forGetter(Foundations::familyCohesion),
			CHANCE.optionalFieldOf("dead_end_pillars_6_chance", .5).forGetter(Foundations::deadEndPillars6),
			CHANCE.optionalFieldOf("isolated_pillars_6_chance", .5).forGetter(Foundations::isolatedPillars6),
			Codec.BOOL.optionalFieldOf("dense_pillars_7", true).forGetter(Foundations::densePillars7),
			Codec.STRING.listOf().xmap(Set::copyOf, java.util.ArrayList::new).optionalFieldOf("always_supported_modules", JUNCTIONS).forGetter(Foundations::alwaysSupportedModules),
			Codec.BOOL.optionalFieldOf("dense_pillars_3", false).forGetter(Foundations::densePillars3)
		).apply(i, Foundations::new)).validate(value -> value.pillars3 + value.pillars8 <= 1
			&& Set.of("bridge", "corner", "dead_end", "three_way_crossroads", "crossroads", "stairs").containsAll(value.alwaysSupportedModules)
			? DataResult.success(value) : DataResult.error(() -> "Foundation family weights must sum to at most 1 and always_supported_modules entries must be known"));
	}

	/** Thin, finite, branching fracture sheets shared by floors and foundations. */
	public record Cracks(boolean enabled, int spacing, double density, double length, double width, double branchChance, double noiseChance) {
		public static final Cracks DEFAULT = new Cracks(true, 32, .75, 28, 1.15, .65, .08);
		public Cracks(boolean enabled, int spacing, double density, double length, double width, double branchChance) {
			this(enabled, spacing, density, length, width, branchChance, 0);
		}
		public static final Codec<Cracks> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Cracks::enabled),
			Codec.intRange(16, 128).optionalFieldOf("spacing_blocks", 32).forGetter(Cracks::spacing),
			CHANCE.optionalFieldOf("density", .75).forGetter(Cracks::density),
			Codec.doubleRange(8, 64).optionalFieldOf("length_blocks", 28.0).forGetter(Cracks::length),
			Codec.doubleRange(.5, 2).optionalFieldOf("width_blocks", 1.15).forGetter(Cracks::width),
			CHANCE.optionalFieldOf("branch_chance", .65).forGetter(Cracks::branchChance),
			CHANCE.optionalFieldOf("noise_chance", .08).forGetter(Cracks::noiseChance)
		).apply(i, Cracks::new));
	}
}
