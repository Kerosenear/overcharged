package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

/** One set and one window palette per connected architecture zone.
 * Missing NBT never changes that identity or falls back to another set. */
final class NetherMegaArchitecture {
	record Settings(boolean enabled, int planningRegionSectors, int minZoneSectors, int maxZoneSectors,
		double modulesPerSector, Map<String, Double> weights, double closedNeighbourChance,
		double columnsChance, Set<String> columnsSets, double ruinedSetChance, double ruinedNeighbourChance, double ruinedModuleChance) {
		private static final Map<String, Double> WEIGHTS = Map.of("open_1", 1.0, "open_2", 1.0, "closed_1", 1.0, "closed_2", 1.0, "ribcage", 1.0, "alley", 1.0);
		private static final Set<String> COLUMNS = Set.of("open_1", "open_2", "ribcage");
		static final Settings DEFAULT = new Settings(true, 16, 3, 5, 20.0 / 3.0, WEIGHTS, .75, .25, COLUMNS, .15, .30, .35);
		Settings(boolean enabled, int planningRegionSectors, int minZoneSectors, int maxZoneSectors,
			double modulesPerSector, Map<String, Double> weights, double closedNeighbourChance,
			double columnsChance, Set<String> columnsSets) {
			this(enabled, planningRegionSectors, minZoneSectors, maxZoneSectors, modulesPerSector, weights,
				closedNeighbourChance, columnsChance, columnsSets, .15, .30, .35);
		}
		Settings { weights = Collections.unmodifiableMap(new TreeMap<>(weights)); columnsSets = Set.copyOf(columnsSets); }
		static final Codec<Settings> CODEC = RecordCodecBuilder.<Settings>create(i -> i.group(
			Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Settings::enabled),
			Codec.intRange(8, 32).optionalFieldOf("planning_region_sectors", 16).forGetter(Settings::planningRegionSectors),
			Codec.intRange(1, 16).optionalFieldOf("min_zone_sectors", 3).forGetter(Settings::minZoneSectors),
			Codec.intRange(1, 16).optionalFieldOf("max_zone_sectors", 5).forGetter(Settings::maxZoneSectors),
			Codec.doubleRange(1, 9).optionalFieldOf("modules_per_sector", 20.0 / 3.0).forGetter(Settings::modulesPerSector),
			Codec.unboundedMap(Codec.STRING, Codec.doubleRange(0, 1000)).optionalFieldOf("set_weights", WEIGHTS).forGetter(Settings::weights),
			Codec.doubleRange(0, 1).optionalFieldOf("closed_neighbour_chance", .75).forGetter(Settings::closedNeighbourChance),
			Codec.doubleRange(0, 1).optionalFieldOf("columns_1_chance", .25).forGetter(Settings::columnsChance),
			Codec.STRING.listOf().xmap(Set::copyOf, ArrayList::new).optionalFieldOf("columns_1_sets", COLUMNS).forGetter(Settings::columnsSets),
			Codec.doubleRange(0, 1).optionalFieldOf("ruined_set_chance", .15).forGetter(Settings::ruinedSetChance),
			Codec.doubleRange(0, 1).optionalFieldOf("ruined_neighbour_chance", .30).forGetter(Settings::ruinedNeighbourChance),
			Codec.doubleRange(0, 1).optionalFieldOf("ruined_module_chance", .35).forGetter(Settings::ruinedModuleChance)
		).apply(i, Settings::new)).validate(s -> s.minZoneSectors <= s.maxZoneSectors
			&& s.weights.values().stream().mapToDouble(Double::doubleValue).sum() > 0
			&& s.weights.size() <= 32 && s.weights.keySet().stream().allMatch(k -> k.matches("[a-z0-9_]+"))
			? DataResult.success(s) : DataResult.error(() -> "Architecture requires min_zone_sectors <= max_zone_sectors, positive total weight and at most 32 valid set names"));
	}

	/** Bounded, load-order-independent zoning over the actual connected module graph.
	 * Multi-source graph growth makes every resulting zone connected. */
	static final class MapPlanner {
		private static final long REGION = 0x415243485245474EL, ROOT = 0x41524348524F4F54L, TIE = 0x4152434854494553L;
		private final long seed;
		private final Settings settings;
		private final NetherMegaPlanner owner;
		private final Map<Pos, Map<Pos, Assignment>> regions = new LinkedHashMap<>(8, .75f, true);
		MapPlanner(long seed, Settings settings, NetherMegaPlanner owner) { this.seed = seed; this.settings = settings; this.owner = owner; }

		synchronized Spec assign(int cellX, int cellZ, NetherMegaPlanner.Tile tile) {
			if (!settings.enabled || !architected(tile)) return null;
			Assignment a = assignmentFor(cellX,cellZ,tile);
			if (a == null) throw new IllegalStateException("Eligible architecture module was not zoned at " + cellX + "," + cellZ);
			var profile = owner.profile(tile);
			String set = profile.architectureSet().orElse(a.set);
			String ordinaryVariant = profile.architectureVariant().orElse(set);
			boolean columns = profile.architectureSet().isEmpty() && tile.moduleName().equals("bridge") && settings.columnsSets.contains(set)
				&& unit(NetherMegaStructure.mix(seed ^ 0x434F4C554D4E5331L, cellX, cellZ)) < settings.columnsChance;
			String module = tile.template().getPath().substring("nether_megastructure/layout/".length());
			long decoration = NetherMegaStructure.mix(seed ^ 0x4445434F525F4152L, cellX, cellZ);
			boolean moduleRuined = a.ruined && unit(NetherMegaStructure.mix(seed ^ 0x5255494E4D4F4455L, cellX, cellZ)) < settings.ruinedModuleChance;
			long ruinSeed = seed ^ 0x5255494E47454F4DL;
			double ruinLevel = NetherMegaRuins.level(ruinSeed, cellX, cellZ);
			int ruinedNeighbours = 0;
			if (moduleRuined) for (int i = 0; i < NetherMegaPlanner.SIDES.length; i++) {
				Direction d = NetherMegaPlanner.SIDES[i];
				if (ruinedAt(cellX + d.getStepX(), cellZ + d.getStepZ())) ruinedNeighbours |= 1 << i;
			}
			return new Spec(set, columns ? "columns_1" : ordinaryVariant, module, tile.mask(), a.root.x, a.root.z,
				tile.biome(), a.window, cellX, cellZ, decoration, a.ruined, moduleRuined, ruinLevel, ruinSeed, ruinedNeighbours, "",tile.low());
		}

		/** Stairs inherit the upper-floor zone, never the zone before their low end.
		 * If an all-platform upper component has no ordinary architecture identity,
		 * give only the stair a deterministic fallback identity. */
		private Assignment assignmentFor(int cellX,int cellZ,NetherMegaPlanner.Tile tile) {
			if(tile.low()==null) return assignmentAt(cellX,cellZ);
			Assignment upper=assignmentAt(cellX-tile.low().getStepX(),cellZ-tile.low().getStepZ());
			if(upper!=null) return upper;
			Pos root=new Pos(cellX,cellZ); Random random=new Random(NetherMegaStructure.mix(seed^0x5354414952415243L,cellX,cellZ));
			return new Assignment(choose(new ArrayList<>(settings.weights.entrySet()),random.nextDouble()),random.nextInt(9),root,false);
		}

		private boolean ruinedAt(int cellX, int cellZ) {
			var tile = owner.tile(cellX, cellZ); if (!architected(tile)) return false;
			Assignment assignment = assignmentFor(cellX,cellZ,tile);
			return assignment != null && assignment.ruined
				&& unit(NetherMegaStructure.mix(seed ^ 0x5255494E4D4F4455L, cellX, cellZ)) < settings.ruinedModuleChance;
		}

		synchronized NetherMegaPlanner.Cell zone(int cellX, int cellZ) {
			var tile=owner.tile(cellX,cellZ);
			Assignment a = !settings.enabled || tile==null ? null : tile.low()!=null && architected(tile)
				? assignmentFor(cellX,cellZ,tile) : assignmentAt(cellX,cellZ);
			return a == null ? null : new NetherMegaPlanner.Cell(a.root.x, a.root.z);
		}

		private Assignment assignmentAt(int cellX, int cellZ) {
			int span = settings.planningRegionSectors * 3;
			Pos region = new Pos(Math.floorDiv(cellX, span), Math.floorDiv(cellZ, span));
			Map<Pos, Assignment> assignments = regions.get(region);
			if (assignments == null) {
				assignments = build(region);
				if (regions.size() >= 8) regions.remove(regions.keySet().iterator().next());
				regions.put(region, assignments);
			}
			return assignments.get(new Pos(cellX, cellZ));
		}

		private Map<Pos, Assignment> build(Pos region) {
			int span = settings.planningRegionSectors * 3, ox = region.x * span, oz = region.z * span;
			Map<Pos, NetherMegaPlanner.Tile> cells = new HashMap<>();
			for (int z = 0; z < span; z++) for (int x = 0; x < span; x++) {
				Pos p = new Pos(ox + x, oz + z); NetherMegaPlanner.Tile tile = owner.tile(p.x, p.z);
				if (tile != null) cells.put(p, tile);
			}
			List<Zone> zones = new ArrayList<>(); Set<Pos> unseen = new HashSet<>(cells.keySet());
			while (!unseen.isEmpty()) {
				Pos root = unseen.stream().min(this::compareHash).orElseThrow();
				Set<Pos> component = component(root, cells, unseen);
				if (component.stream().anyMatch(p -> eligible(cells.get(p)))) zones.addAll(partition(component, cells));
			}
			assignIdentities(zones, cells);
			Map<Pos, Assignment> result = new HashMap<>();
			for (Zone zone : zones) for (Pos p : zone.members)
				result.put(p, new Assignment(zone.set, zone.window, zone.root, zone.ruined));
			return Map.copyOf(result);
		}

		private Set<Pos> component(Pos root, Map<Pos, NetherMegaPlanner.Tile> cells, Set<Pos> unseen) {
			Set<Pos> result = new LinkedHashSet<>(); ArrayDeque<Pos> queue = new ArrayDeque<>();
			queue.add(root); unseen.remove(root);
			while (!queue.isEmpty()) {
				Pos p = queue.remove(); result.add(p);
				for (int i = 0; i < NetherMegaPlanner.SIDES.length; i++) {
					Pos n = p.neighbour(NetherMegaPlanner.SIDES[i]);
					if (unseen.contains(n) && connected(p, n, i, cells)) { unseen.remove(n); queue.add(n); }
				}
			}
			return result;
		}

		private List<Zone> partition(Set<Pos> component, Map<Pos, NetherMegaPlanner.Tile> cells) {
			int minModules = Math.max(1, (int) Math.round(settings.minZoneSectors * settings.modulesPerSector));
			int maxModules = Math.max(minModules, (int) Math.round(settings.maxZoneSectors * settings.modulesPerSector));
			Pos treeRoot = component.stream().min(this::compareHash).orElseThrow();
			Map<Pos, Pos> parent = new HashMap<>(); Map<Pos, List<Pos>> children = new HashMap<>();
			List<Pos> order = new ArrayList<>(); ArrayDeque<Pos> queue = new ArrayDeque<>();
			parent.put(treeRoot, treeRoot); queue.add(treeRoot);
			while (!queue.isEmpty()) {
				Pos p = queue.remove(); order.add(p);
				for (int i = 0; i < NetherMegaPlanner.SIDES.length; i++) {
					Pos n = p.neighbour(NetherMegaPlanner.SIDES[i]);
					if (component.contains(n) && !parent.containsKey(n) && connected(p, n, i, cells)) {
						parent.put(n, p); children.computeIfAbsent(p, ignored -> new ArrayList<>()).add(n); queue.add(n);
					}
				}
			}
			Map<Pos, Partial> remainders = new HashMap<>(); List<Zone> zones = new ArrayList<>();
			for (int index = order.size() - 1; index >= 0; index--) {
				Pos p = order.get(index); Partial partial = new Partial(); partial.add(p, eligible(cells.get(p)));
				List<Partial> childParts = new ArrayList<>();
				for (Pos child : children.getOrDefault(p, List.of())) {
					Partial childPart = remainders.get(child); if (childPart != null) childParts.add(childPart);
				}
				childParts.sort(Comparator.comparingInt((Partial part) -> part.weight).reversed());
				for (Partial child : childParts) {
					if (partial.weight + child.weight > maxModules && child.weight >= minModules) zones.add(zone(child, cells));
					else partial.add(child);
				}
				int sectors = settings.minZoneSectors + (int) Math.floor(unit(NetherMegaStructure.mix(seed ^ REGION, p.x, p.z))
					* (settings.maxZoneSectors - settings.minZoneSectors + 1));
				int target = Math.max(1, (int) Math.round(sectors * settings.modulesPerSector));
				if (!p.equals(treeRoot) && partial.weight >= target) { zones.add(zone(partial, cells)); remainders.put(p, null); }
				else remainders.put(p, partial);
			}
			Partial rootPart = remainders.get(treeRoot);
			if (rootPart != null && !rootPart.members.isEmpty()) {
				if (rootPart.weight >= minModules || zones.isEmpty()) zones.add(zone(rootPart, cells));
				else {
					Map<Pos, Zone> owners = new HashMap<>(); for (Zone zone : zones) for (Pos p : zone.members) owners.put(p, zone);
					Zone merge = null;
					for (Pos p : rootPart.members) for (int direction = 0; direction < NetherMegaPlanner.SIDES.length; direction++) {
						Pos neighbour = p.neighbour(NetherMegaPlanner.SIDES[direction]); Zone candidate = owners.get(neighbour);
						if (candidate != null && connected(p, neighbour, direction, cells)
							&& (merge == null || eligibleCount(candidate, cells) < eligibleCount(merge, cells))) merge = candidate;
					}
					if (merge == null) zones.add(zone(rootPart, cells)); else merge.members.addAll(rootPart.members);
				}
			}
			return zones;
		}

		private Zone zone(Partial partial, Map<Pos, NetherMegaPlanner.Tile> cells) {
			Pos root = partial.members.stream().filter(p -> eligible(cells.get(p))).min(this::compareHash).orElseThrow();
			Zone zone = new Zone(root); zone.members.addAll(partial.members); return zone;
		}
		private int eligibleCount(Zone zone, Map<Pos, NetherMegaPlanner.Tile> cells) {
			return (int) zone.members.stream().filter(p -> eligible(cells.get(p))).count();
		}

		private void assignIdentities(List<Zone> zones, Map<Pos, NetherMegaPlanner.Tile> cells) {
			Map<Pos, Zone> owners = new HashMap<>(); for (Zone z : zones) for (Pos p : z.members) owners.put(p, z);
			for (Zone zone : zones) for (Pos p : zone.members) for (int i = 0; i < NetherMegaPlanner.SIDES.length; i++) {
				Pos n = p.neighbour(NetherMegaPlanner.SIDES[i]); Zone other = owners.get(n);
				if (other != null && other != zone && connected(p, n, i, cells)) zone.neighbours.add(other);
			}
			List<Zone> order = new ArrayList<>(zones); order.sort((a, b) -> compareHash(a.root, b.root));
			double total = settings.weights.values().stream().mapToDouble(Double::doubleValue).sum();
			double closed = settings.weights.getOrDefault("closed_1", 0.0) + settings.weights.getOrDefault("closed_2", 0.0);
			for (Zone zone : order) {
				if (zone.set != null) continue;
				Random random = new Random(NetherMegaStructure.mix(seed ^ 0x4152434850414952L, zone.root.x, zone.root.z));
				List<Zone> candidates = zone.neighbours.stream().filter(z -> z.set == null)
					.sorted((a, b) -> compareHash(a.root, b.root)).toList();
				if (!candidates.isEmpty() && random.nextDouble() < settings.closedNeighbourChance) {
					Zone other = candidates.get(random.nextInt(candidates.size()));
					if (closed > 0 && random.nextDouble() < closed / total) {
						double w1 = settings.weights.getOrDefault("closed_1", 0.0), w2 = settings.weights.getOrDefault("closed_2", 0.0);
						if (w1 > 0 && w2 > 0) { boolean flip = random.nextBoolean(); zone.set = flip ? "closed_1" : "closed_2"; other.set = flip ? "closed_2" : "closed_1"; }
						else zone.set = other.set = w1 > 0 ? "closed_1" : "closed_2";
					} else {
						List<Map.Entry<String, Double>> open = settings.weights.entrySet().stream()
							.filter(e -> !e.getKey().equals("closed_1") && !e.getKey().equals("closed_2")).toList();
						zone.set = choose(open, random.nextDouble()); other.set = choose(open, random.nextDouble());
					}
				} else zone.set = choose(new ArrayList<>(settings.weights.entrySet()), random.nextDouble());
			}
			for (Zone zone : zones) {
				zone.window = new Random(NetherMegaStructure.mix(seed ^ 0x57494E444F575F39L, zone.root.x, zone.root.z)).nextInt(9);
				zone.primaryRuined = unit(NetherMegaStructure.mix(seed ^ 0x5255494E53455431L, zone.root.x, zone.root.z)) < settings.ruinedSetChance;
			}
			for (Zone zone : zones) {
				zone.ruined = zone.primaryRuined;
				if (!zone.ruined && zone.neighbours.stream().anyMatch(n -> n.primaryRuined))
					zone.ruined = unit(NetherMegaStructure.mix(seed ^ 0x5255494E4E454947L, zone.root.x, zone.root.z)) < settings.ruinedNeighbourChance;
			}
		}

		private boolean connected(Pos a, Pos b, int direction, Map<Pos, NetherMegaPlanner.Tile> cells) {
			var first = cells.get(a); var second = cells.get(b);
			return first != null && second != null && first.low() == null && second.low() == null
				&& owner.sameBiomeInstance(new NetherMegaPlanner.Cell(a.x, a.z), new NetherMegaPlanner.Cell(b.x, b.z)) && first.floorY() == second.floorY()
				&& (first.mask() & 1 << direction) != 0 && (second.mask() & 1 << ((direction + 2) & 3)) != 0;
		}
		private int compareHash(Pos a, Pos b) { return Long.compareUnsigned(hash(a), hash(b)); }
		private long hash(Pos p) { return NetherMegaStructure.mix(seed ^ ROOT, p.x, p.z); }
		private long tie(Pos p, int zone) { return NetherMegaStructure.mix(seed ^ TIE ^ zone, p.x, p.z); }
	}

	private static boolean eligible(NetherMegaPlanner.Tile tile) { return tile != null && !tile.platform() && tile.low() == null && !tile.biome().equals("old_city"); }
	private static boolean architected(NetherMegaPlanner.Tile tile) { return tile != null && !tile.platform() && !tile.biome().equals("old_city"); }
	private static double unit(long bits) { return (bits >>> 11) * 0x1.0p-53; }
	private static String choose(List<Map.Entry<String, Double>> choices, double roll) {
		double total = choices.stream().mapToDouble(Map.Entry::getValue).sum(), target = roll * total;
		for (var e : choices) { target -= e.getValue(); if (target < 0) return e.getKey(); }
		throw new IllegalArgumentException("No architecture choices with positive weight");
	}

	record Spec(String set, String variant, String module, int mask, int districtX, int districtZ, String biome,
		int window, int cellX, int cellZ, long decorationSeed, boolean zoneRuined, boolean ruined, double ruinLevel,
		long ruinSeed, int ruinedNeighbours, String foundation, Direction stairLow) {
		Spec(String set,String variant,String module,int mask,int districtX,int districtZ,String biome,int window,int cellX,int cellZ,long decorationSeed,
			boolean zoneRuined,boolean ruined,double ruinLevel,long ruinSeed,int ruinedNeighbours,String foundation) {
			this(set,variant,module,mask,districtX,districtZ,biome,window,cellX,cellZ,decorationSeed,zoneRuined,ruined,ruinLevel,ruinSeed,ruinedNeighbours,foundation,null);
		}
		Spec(String set, String variant, String module, int mask, int districtX, int districtZ, String biome,
			int window, int cellX, int cellZ, long decorationSeed) {
			this(set, variant, module, mask, districtX, districtZ, biome, window, cellX, cellZ, decorationSeed,
				false, false, 0, 0, 0, "",null);
		}
		Spec(String set, String variant, String module, int mask, int districtX, int districtZ, String biome,
			int window, int cellX, int cellZ, long decorationSeed, boolean zoneRuined, boolean ruined, double ruinLevel, long ruinSeed) {
			this(set, variant, module, mask, districtX, districtZ, biome, window, cellX, cellZ, decorationSeed,
				zoneRuined, ruined, ruinLevel, ruinSeed, 0, "",null);
		}
		Spec(String set, String variant, String module, int mask, int districtX, int districtZ, String biome, int window) {
			this(set, variant, module, mask, districtX, districtZ, biome, window, districtX, districtZ,
				NetherMegaStructure.mix(0x4152434853504543L, districtX, districtZ), false, false, 0, 0, 0, "",null);
		}
		ResourceLocation template() { return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/architecture/" + (module.equals("stairs_small") ? "stairs" : module) + "/" + variant); }
		Spec withFoundation(ResourceLocation id) {
			return new Spec(set, variant, module, mask, districtX, districtZ, biome, window, cellX, cellZ, decorationSeed,
				zoneRuined, ruined, ruinLevel, ruinSeed, ruinedNeighbours, id == null ? "" : id.getPath(),stairLow);
		}
		CompoundTag save() {
			CompoundTag tag = new CompoundTag(); tag.putInt("Version", 5); tag.putString("Set", set); tag.putString("Variant", variant);
			tag.putString("Module", module); tag.putInt("Mask", mask); tag.putInt("DistrictX", districtX); tag.putInt("DistrictZ", districtZ);
			tag.putString("Biome", biome); tag.putInt("Window", window); tag.putInt("CellX", cellX); tag.putInt("CellZ", cellZ);
			tag.putLong("DecorationSeed", decorationSeed); tag.putBoolean("ZoneRuined", zoneRuined); tag.putBoolean("Ruined", ruined);
			tag.putDouble("RuinLevel", ruinLevel); tag.putLong("RuinSeed", ruinSeed); tag.putInt("RuinedNeighbours", ruinedNeighbours);
			if (!foundation.isEmpty()) tag.putString("Foundation", foundation); if(stairLow!=null) tag.putString("StairLow",stairLow.getName()); return tag;
		}
		static Spec load(CompoundTag tag) {
			int dx = tag.getInt("DistrictX"), dz = tag.getInt("DistrictZ");
			return new Spec(tag.getString("Set"), tag.getString("Variant"), tag.getString("Module"), tag.getInt("Mask"), dx, dz,
					tag.getString("Biome"), tag.getInt("Window"), tag.contains("CellX") ? tag.getInt("CellX") : dx,
				tag.contains("CellZ") ? tag.getInt("CellZ") : dz, tag.contains("DecorationSeed") ? tag.getLong("DecorationSeed")
					: NetherMegaStructure.mix(0x4152434853504543L, dx, dz), tag.getBoolean("ZoneRuined"), tag.getBoolean("Ruined"),
				tag.contains("RuinLevel") ? tag.getDouble("RuinLevel") : 0, tag.getLong("RuinSeed"), tag.getInt("RuinedNeighbours"),
				tag.contains("Foundation") ? tag.getString("Foundation") : "",tag.contains("StairLow") ? Direction.byName(tag.getString("StairLow")) : null);
		}
	}
	private record Pos(int x, int z) { Pos neighbour(Direction d) { return new Pos(x + d.getStepX(), z + d.getStepZ()); } }
	private record Assignment(String set, int window, Pos root, boolean ruined) {}
	private static final class Partial {
		final Set<Pos> members = new LinkedHashSet<>(); int weight;
		void add(Pos p, boolean eligible) { members.add(p); if (eligible) weight++; }
		void add(Partial other) { members.addAll(other.members); weight += other.weight; }
	}
	private static final class Zone {
		final Pos root; final Set<Pos> members = new LinkedHashSet<>(); final Set<Zone> neighbours = new LinkedHashSet<>();
		String set; int window; boolean primaryRuined, ruined;
		Zone(Pos root) { this.root = root; }
	}
}
