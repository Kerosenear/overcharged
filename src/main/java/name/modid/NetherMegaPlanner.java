package name.modid;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Pure, bounded, seed-addressed planning. No result depends on chunk loading order. */
final class NetherMegaPlanner {
	static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
	private static final Map<Key, NetherMegaPlanner> WORLDS = new LinkedHashMap<>();
	private final long seed;
	private final NetherMegaConfig config;
	private final NetherMegaBiomes.MapPlanner biomes;
	private final NetherMegaArchitecture.MapPlanner architecture;
	private final NetherMegaPlatformSpacing platformSpacing;
	private final NetherMegaCrystalTowers crystalTowers;
	private final Map<Cell, Map<Cell, Tile>> regions = new LinkedHashMap<>(16, .75f, true);
	private final Map<Cell, RawRegion> rawRegions = new LinkedHashMap<>(16, .75f, true);
	private final Map<Cell,Integer> solidPatterns = new LinkedHashMap<>();

	NetherMegaPlanner(long seed, NetherMegaConfig config) {
		this.seed = seed; this.config = config; this.biomes = new NetherMegaBiomes.MapPlanner(seed, config);
		this.architecture = new NetherMegaArchitecture.MapPlanner(seed, config.architecture(), this);
		this.crystalTowers = new NetherMegaCrystalTowers(seed, config, this);
		this.platformSpacing = new NetherMegaPlatformSpacing(seed, config.platforms().planningRegionSectors() * 3, config.platforms(), r -> rawRegion(r).clusters);
	}
	String biome(int sectorX, int sectorZ) { return biomes.biome(sectorX, sectorZ); }
	boolean sameBiomeInstance(Cell a, Cell b) {
		int asx = Math.floorDiv(a.x, 3), asz = Math.floorDiv(a.z, 3), bsx = Math.floorDiv(b.x, 3), bsz = Math.floorDiv(b.z, 3);
		String first = biomes.biome(asx, asz), second = biomes.biome(bsx, bsz);
		return first.equals(second) && (first.equals("default") || biomes.zone(asx, asz).equals(biomes.zone(bsx, bsz)));
	}
	NetherMegaBiomes.Profile profile(Tile tile) { return config.biomes().profile(tile.biome); }
	NetherMegaArchitecture.Spec architecture(int x, int z) { return architecture.assign(x, z, tile(x, z)); }
	Cell architectureZone(int x, int z) { return architecture.zone(x, z); }
	int crystalTowerRooms(int x, int z) { return crystalTowers.rooms(x,z); }
	static synchronized NetherMegaPlanner get(long seed, NetherMegaConfig config) {
		Key key = new Key(seed, config);
		if (!WORLDS.containsKey(key) && WORLDS.size() >= 8) WORLDS.remove(WORLDS.keySet().iterator().next());
		return WORLDS.computeIfAbsent(key, ignored -> new NetherMegaPlanner(seed, config));
	}

	synchronized Tile tile(int x, int z) {
		int span = config.platforms().planningRegionSectors() * 3;
		Cell region = new Cell(Math.floorDiv(x, span), Math.floorDiv(z, span));
		Map<Cell, Tile> tiles = regions.get(region);
		if (tiles == null) {
			tiles = buildRegion(region);
			if (regions.size() >= 64) regions.remove(regions.keySet().iterator().next());
			regions.put(region, tiles);
		}
		return tiles.get(new Cell(x, z));
	}

	private RawRegion rawRegion(Cell region) {
		RawRegion raw = rawRegions.get(region);
		if (raw == null) {
			raw = buildRawRegion(region);
			if (rawRegions.size() >= 256) rawRegions.remove(rawRegions.keySet().iterator().next());
			rawRegions.put(region, raw);
		}
		return raw;
	}
	private RawRegion buildRawRegion(Cell region) {
		int sectors = config.platforms().planningRegionSectors();
		Map<Cell, Tile> result = new LinkedHashMap<>();
		List<Cell> seeds = new ArrayList<>();
		for (int sz = region.z * sectors; sz < (region.z + 1) * sectors; sz++)
			for (int sx = region.x * sectors; sx < (region.x + 1) * sectors; sx++) {
				if (NetherMegaStructure.isEmptySector(seed, sx, sz, config.layout())) continue;
				String biome = biome(sx, sz);
				var profile = config.biomes().profile(biome);
				int sameBiomeNeighbours = samePatchMask(sx, sz, biome);
				int allowedNeighbours = NetherMegaStructure.externalMask(seed, sx, sz, config.layout(),
					profile.elongated(), sameBiomeNeighbours, 15);
				// Intersect both sector declarations before authoring either face. An
				// ordinary sector offers all edges; an elongated sector offers at most two.
				for (int i = 0; i < SIDES.length; i++) if ((allowedNeighbours & 1 << i) != 0) {
					Direction side = SIDES[i]; int nx = sx + side.getStepX(), nz = sz + side.getStepZ();
					String neighbourBiome = this.biome(nx, nz); var neighbourProfile = config.biomes().profile(neighbourBiome);
					int neighbourSame = samePatchMask(nx, nz, neighbourBiome);
					int neighbourMask = NetherMegaStructure.externalMask(seed, nx, nz, config.layout(),
						neighbourProfile.elongated(), neighbourSame, 15);
					if ((neighbourMask & 1 << ((i + 2) & 3)) == 0) allowedNeighbours &= ~(1 << i);
				}
				var layout = NetherMegaStructure.createBiomeLayout(seed, sx, sz, config, profile, 0, null,
					sameBiomeNeighbours, allowedNeighbours);
				for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
					int mask = layout.mask()[z][x];
					if (!layout.active()[z][x] || mask == 0) continue;
					Cell cell = new Cell(sx * 3 + x, sz * 3 + z);
					result.put(cell, new Tile(mask, false, profile.layoutFamily() == NetherMegaBiomes.Family.EXTRA_SMALL ? 47 : 46, null, biome, profile.layoutFamily()));
					if (profile.allowsPlatforms() && roll(0x504C4154464F524DL, cell.x, cell.z) < profile.platforms(config).chance(mask)) seeds.add(cell);
				}
			}
		Random ordering = new Random(NetherMegaStructure.mix(seed ^ 0x504C41544F524445L, region.x, region.z));
		Collections.shuffle(seeds, ordering);
		// Materialize all independent seed rolls before growth; infected seeds still
		// keep their own configured first attempt; infected cells use the continuation rate.
		for (Cell cell : seeds) result.put(cell, result.get(cell).asPlatform());
		for (Cell root : seeds) {
			var platformRules = profile(result.get(root)).platforms(config);
			Random growth = new Random(NetherMegaStructure.mix(seed ^ 0x494E46454354494FL, root.x, root.z));
			Cell current = root;
			for (int step = 0; step < platformRules.maxSpreadSteps(); step++) {
				double chance = step == 0 ? platformRules.firstSpread() : platformRules.continuedSpread();
				if (growth.nextDouble() >= chance) break;
				List<Cell> choices = new ArrayList<>();
				for (Direction side : SIDES) {
					Cell neighbour = current.neighbour(side);
					Tile t = result.get(neighbour);
					if (t != null && !t.platform && t.biome.equals(result.get(root).biome)) choices.add(neighbour);
				}
				if (choices.isEmpty()) break;
				current = choices.get(growth.nextInt(choices.size()));
				result.put(current, result.get(current).asPlatform());
			}
		}
		var cells = new java.util.HashSet<Cell>();
		result.forEach((cell, t) -> { if (t.platform) cells.add(cell); });
		return new RawRegion(Map.copyOf(result), NetherMegaPlatformSpacing.clusters(seed, cells));
	}
	private int samePatchMask(int sx, int sz, String biome) {
		int result = 0;
		for (int i = 0; i < SIDES.length; i++) {
			Direction side = SIDES[i]; int nx = sx + side.getStepX(), nz = sz + side.getStepZ();
			if (biome.equals(this.biome(nx, nz)) && biomes.zone(sx, sz).equals(biomes.zone(nx, nz))) result |= 1 << i;
		}
		return result;
	}
	private Map<Cell, Tile> buildRegion(Cell region) {
		int sectors = config.platforms().planningRegionSectors();
		Map<Cell, Tile> result = new LinkedHashMap<>(rawRegion(region).tiles);
		var selected = platformSpacing.select(region);
		result.replaceAll((cell, tile) -> tile.platform && !selected.contains(cell) ? new Tile(tile.mask, false, tile.floorY, null, tile.biome, tile.family) : tile);
		planUpperFloors(region, sectors, result);
		return Map.copyOf(result);
	}

	/** Plans independent 1..15-module upper components over the real module graph.
	 * Cross-height edges are cut symmetrically; the sole remaining transition is
	 * the stair's low/high pair. A one-cell planning-region rim remains lower, so
	 * neighbouring regions never need recursive height queries. */
	private void planUpperFloors(Cell region, int sectors, Map<Cell, Tile> result) {
		int span = sectors * 3, minX = region.x * span, minZ = region.z * span, maxX = minX + span - 1, maxZ = minZ + span - 1;
		List<StairPlan> plans = new ArrayList<>();
		for (int sz = region.z * sectors; sz < (region.z + 1) * sectors; sz++) for (int sx = region.x * sectors; sx < (region.x + 1) * sectors; sx++) {
			var profile = config.biomes().profile(biome(sx, sz)); var rules = profile.layout(config);
			if (profile.layoutFamily() == NetherMegaBiomes.Family.EXTRA_SMALL || rules.stairs() <= 0 || roll(0x5354414952534543L, sx, sz) >= rules.stairs()) continue;
			List<Cell> candidates = new ArrayList<>();
			for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				Cell cell = new Cell(sx * 3 + x, sz * 3 + z); Tile tile = result.get(cell);
				if (tile == null || tile.platform || (tile.mask != 5 && tile.mask != 10) || !insideRim(cell, minX, minZ, maxX, maxZ)) continue;
				boolean valid = true; for (Direction d : SIDES) if ((tile.mask & bit(d)) != 0) {
					Cell next = cell.neighbour(d); Tile neighbour = result.get(next); valid &= neighbour != null && sameBiomeInstance(cell, next);
				}
				if (valid) candidates.add(cell);
			}
			if (candidates.isEmpty()) continue;
			candidates.sort(Comparator.comparingLong(c -> NetherMegaStructure.mix(seed ^ 0x535441495243414EL, c.x, c.z)));
			Cell stair = candidates.get(0); Tile tile = result.get(stair); List<Direction> directions = new ArrayList<>();
			for (Direction d : SIDES) if ((tile.mask & bit(d)) != 0) directions.add(d);
			boolean flip = roll(0x5354414952444952L, stair.x, stair.z) < .5; Direction low = directions.get(flip ? 1 : 0);
			Cell high = stair.neighbour(low.getOpposite()), lowCell = stair.neighbour(low);
			if (!insideRim(high, minX, minZ, maxX, maxZ) || !insideRim(lowCell, minX, minZ, maxX, maxZ)) continue;
			int range = rules.floorTwoMaxModules() - rules.floorTwoMinModules() + 1;
			int target = rules.floorTwoMinModules() + (int) Math.floor(roll(0x464C4F4F52325A45L, stair.x, stair.z) * range);
			plans.add(new StairPlan(stair, low, target, rules.floorTwoMaxModules(), NetherMegaStructure.mix(seed ^ 0x464C4F4F52325052L, stair.x, stair.z)));
		}
		plans.sort((a, b) -> Long.compareUnsigned(a.priority, b.priority));
		Set<Cell> reserved = new HashSet<>(); Map<Cell, Cell> upperOwners = new HashMap<>(); Map<Cell, Direction> stairs = new HashMap<>();
		for (StairPlan plan : plans) {
			Cell stair = plan.cell, high = stair.neighbour(plan.low.getOpposite()), low = stair.neighbour(plan.low);
			if (reserved.contains(stair) || reserved.contains(high) || reserved.contains(low)) continue;
			Tile root = result.get(stair); if (root == null) continue;
			Set<Cell> upper = new LinkedHashSet<>(); List<Cell> frontier = new ArrayList<>(); frontier.add(high);
			while (upper.size() < plan.target && !frontier.isEmpty()) {
				frontier.sort(Comparator.comparingLong(c -> NetherMegaStructure.mix(seed ^ plan.priority, c.x, c.z)));
				Cell cell = frontier.remove(0); Tile tile = result.get(cell);
				if (tile == null || cell.equals(low) || reserved.contains(cell) || upper.contains(cell) || !sameBiomeInstance(stair, cell) || !insideRim(cell, minX, minZ, maxX, maxZ)) continue;
				upper.add(cell);
				for (Direction d : SIDES) if ((tile.mask & bit(d)) != 0) { Cell next = cell.neighbour(d); if (!next.equals(stair)) frontier.add(next); }
			}
			if (upper.isEmpty()) continue;
			// Do not strand a lower leaf when its only edge would be cut. Absorb it
			// into the upper component while the configured maximum still permits it.
			boolean changed;
			do {
				changed = false;
				for (var entry : result.entrySet()) {
					Cell cell = entry.getKey(); Tile tile = entry.getValue();
					if (upper.contains(cell) || reserved.contains(cell) || cell.equals(stair) || cell.equals(low) || !sameBiomeInstance(stair, cell) || !insideRim(cell, minX, minZ, maxX, maxZ)) continue;
					int remaining = 0, raised = 0;
					for (Direction d : SIDES) if ((tile.mask & bit(d)) != 0) {
						Cell next = cell.neighbour(d); if (upper.contains(next)) raised++; else remaining++;
					}
					if (raised > 0 && remaining == 0 && upper.size() < plan.maximum) { upper.add(cell); changed = true; }
				}
			} while (changed);
			stairs.put(stair, plan.low); reserved.add(stair); reserved.add(low); reserved.addAll(upper);
			for (Cell cell : upper) upperOwners.put(cell, stair);
		}
		for (var entry : new ArrayList<>(result.entrySet())) {
			Cell cell = entry.getKey(); Tile tile = entry.getValue();
			Direction low = stairs.get(cell); if (low != null) tile = new Tile(tile.mask, false, 46, low, tile.biome, tile.family);
			else if (upperOwners.containsKey(cell)) tile = new Tile(tile.mask, tile.platform, 58, null, tile.biome, tile.family);
			result.put(cell, tile);
		}
		boolean pruned;
		do {
			pruned = false; List<Cell> empty = new ArrayList<>();
			for (var entry : new ArrayList<>(result.entrySet())) {
				Cell cell = entry.getKey(); Tile tile = entry.getValue(); int mask = tile.mask;
				for (Direction d : SIDES) if ((mask & bit(d)) != 0) {
					Cell next = cell.neighbour(d); Tile other = result.get(next);
					boolean internal = next.x >= minX && next.x <= maxX && next.z >= minZ && next.z <= maxZ;
					if (other == null && internal || other != null && !floorEdge(tile, cell, other, next, d, upperOwners)) mask &= ~bit(d);
				}
				if (mask == 0) empty.add(cell);
				else if (mask != tile.mask) result.put(cell, new Tile(mask, tile.platform, tile.floorY, tile.low, tile.biome, tile.family));
			}
			for (Cell cell : empty) { result.remove(cell); upperOwners.remove(cell); stairs.remove(cell); pruned = true; }
		} while (pruned);
	}
	private static boolean insideRim(Cell c, int minX, int minZ, int maxX, int maxZ) { return c.x > minX + 1 && c.x < maxX - 1 && c.z > minZ + 1 && c.z < maxZ - 1; }
	private static boolean floorEdge(Tile a, Cell ac, Tile b, Cell bc, Direction fromA, Map<Cell, Cell> owners) {
		if (a.low != null) return fromA == a.low ? b.floorY == 46 : fromA == a.low.getOpposite() && b.floorY == 58;
		if (b.low != null) { Direction fromB = fromA.getOpposite(); return fromB == b.low ? a.floorY == 46 : fromB == b.low.getOpposite() && a.floorY == 58; }
		return a.floorY == b.floorY && (a.floorY != 58 || Objects.equals(owners.get(ac), owners.get(bc)));
	}
	private static int bit(Direction direction) { for (int i = 0; i < SIDES.length; i++) if (SIDES[i] == direction) return 1 << i; return 0; }
	private record StairPlan(Cell cell, Direction low, int target, int maximum, long priority) {}

	synchronized Foundation foundation(int x, int z) {
		Tile tile = tile(x, z);
		if (tile == null) return null;
		int pairMask = tile.platform ? platformPairMask(new Cell(x, z)) : 0;
		if (pairMask != 0) return new Foundation(NetherMegaSolids.FULL, pairMask);
		var profile = profile(tile);
		var rules = profile.foundations(config);
		if (profile.onlyFoundation().isPresent()) return new Foundation(profile.onlyFoundation().get(), -1);
		if (!tile.platform) {
			// Every upper-floor module must have a shaft to bedrock. Applying the
			// lower-floor "interior may be bare" rule here left complete floor-two
			// components visibly floating when their cells were surrounded.
			boolean edge = tile.floorY == NetherMegaStructure.FLOOR_TWO_Y;
			for (Direction side : SIDES) if (tile(x + side.getStepX(), z + side.getStepZ()) == null) edge = true;
			if (!edge && !rules.alwaysSupportedModules().contains(tile.moduleName())) return roll(0x494E544552494F52L, x, z) < rules.interiorPillars()
				? new Foundation(base("pillars_2/pillars_2"), -1) : null;
			return roomFoundation(x, z);
		}
		if (!participant(new Cell(x, z))) return new Foundation(base("pillars_6/pillars_6"), -1);
		int mask = solidMask(new Cell(x, z));
		return new Foundation(mask == 0 ? base("pillars_4/pillars_4") : NetherMegaSolids.FULL, mask);
	}
	/** The same coherent family even when an interior module normally has no base. */
	Foundation roomFoundation(int x, int z) {
		var rules = profile(tile(x, z)).foundations(config);
			int span = rules.familyRegionCells();
			boolean coherent = roll(0x46414D494C595F43L, x, z) < rules.familyCohesion();
			double choice = coherent ? roll(0x46414D494C595F52L, Math.floorDiv(x, span), Math.floorDiv(z, span))
				: roll(0x46414D494C595F49L, x, z);
			String family = choice < rules.pillars3() ? "pillars_3/pillars_3"
				: choice < rules.pillars3() + rules.pillars8() ? "pillars_8/pillars_8" : "pillars_7/pillars_7";
			return new Foundation(base(family), -1);
	}

	private boolean participant(Cell cell) {
		Tile t = tile(cell.x, cell.z);
		if (t == null || !t.platform) return false;
		if (platformPairMask(cell) != 0) return true;
		var fixed = profile(t).onlyFoundation();
		if (fixed.isPresent()) return !fixed.get().equals(base("pillars_6/pillars_6"));
		int degree = 0;
		for (Direction side : SIDES) if (platformBeside(cell, cell.neighbour(side))) degree++;
		return keepsSolid(degree, roll(0x444541445F504936L, cell.x, cell.z), roll(0x49534F4C5F504936L, cell.x, cell.z), profile(t).foundations(config));
	}

	/** Exactly two connected platforms: inspect the original final layout, never
	 * the P6-pruned graph. Both members remain solid, even across region borders. */
	int platformPairMask(Cell cell) {
		if (!platform(cell.x, cell.z)) return 0;
		int mask = 0; Cell neighbour = null;
		for (int i = 0; i < SIDES.length; i++) {
			Cell n = cell.neighbour(SIDES[i]);
			if (platformBeside(cell, n)) { mask |= 1 << i; neighbour = n; }
		}
		if (Integer.bitCount(mask) != 1) return 0;
		int degree = 0;
		for (Direction d : SIDES) { Cell n = neighbour.neighbour(d); if (platformBeside(neighbour, n)) degree++; }
		return degree == 1 ? mask : 0;
	}

	/** Decide once from the unmodified platform graph. Recounting NEVER rerolls P6. */
	static boolean keepsSolid(int originalDegree, double deadEndRoll, double isolatedRoll, NetherMegaConfig.Foundations settings) {
		return switch (originalDegree) {
			case 0 -> isolatedRoll >= settings.isolatedPillars6();
			case 1 -> deadEndRoll >= settings.deadEndPillars6();
			default -> true;
		};
	}
	private boolean platform(int x, int z) { Tile t = tile(x, z); return t != null && t.platform; }
	private boolean platformBeside(Cell first, Cell second) {
		Tile a = tile(first.x, first.z), b = tile(second.x, second.z);
		return a != null && b != null && a.platform && b.platform && a.floorY == b.floorY;
	}
	/** One choice for the entire final, same-floor platform component, including
	 * members whose base is pillars_6. Sector/region boundaries do not split it. */
	synchronized int solidPattern(int x, int z) {
		Cell start=new Cell(x,z); Integer cached=solidPatterns.get(start); if(cached!=null) return cached;
		if(!platform(x,z)) return 1;
		Set<Cell> visited=new HashSet<>(); ArrayDeque<Cell> queue=new ArrayDeque<>(); queue.add(start); visited.add(start);
		Cell root=start;
		while(!queue.isEmpty()) {
			Cell cell=queue.remove();
			if(cell.x<root.x || cell.x==root.x && cell.z<root.z) root=cell;
			for(Direction side:SIDES) { Cell next=cell.neighbour(side); if(!visited.contains(next) && platformBeside(cell,next)) { visited.add(next); queue.add(next); } }
		}
		int variant=NetherMegaSolids.choosePattern(seed,root.x,root.z);
		if(solidPatterns.size()>16384) solidPatterns.clear();
		for(Cell member:visited) solidPatterns.put(member,variant);
		return variant;
	}
	private int solidMask(Cell cell) {
		int mask = 0;
		for (int i = 0; i < SIDES.length; i++) {
			Cell neighbour = cell.neighbour(SIDES[i]);
			if (platformBeside(cell, neighbour) && participant(neighbour)) mask |= 1 << i;
		}
		return mask;
	}
	private double roll(long salt, int x, int z) { return (NetherMegaStructure.mix(seed ^ salt, x, z) >>> 11) * 0x1.0p-53; }
	static ResourceLocation base(String name) { return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/base/" + name); }
	record Cell(int x, int z) { Cell neighbour(Direction d) { return new Cell(x + d.getStepX(), z + d.getStepZ()); } }
	record Tile(int mask, boolean platform, int floorY, Direction low, String biome, NetherMegaBiomes.Family family) {
		Tile asPlatform() { return new Tile(mask, true, floorY, null, biome, family); }
		boolean narrow() { return family == NetherMegaBiomes.Family.EXTRA_SMALL; }
		String moduleName() { return NetherMegaStructure.templateForMask(mask, low != null).getPath().replace("nether_megastructure/layout/", "").replace("_small", ""); }
		ResourceLocation template() { return platform ? NetherMegaStructure.PLATFORM : narrow() ? NetherMegaNarrowLayouts.id(mask) : NetherMegaStructure.templateForMask(mask, low != null); }
	}
	record Foundation(ResourceLocation template, int solidMask) {}
	private record RawRegion(Map<Cell, Tile> tiles, List<NetherMegaPlatformSpacing.Cluster> clusters) {}
	private record Key(long seed, NetherMegaConfig config) {}
}
