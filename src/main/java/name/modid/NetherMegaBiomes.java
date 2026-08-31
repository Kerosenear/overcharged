package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Internal structure biomes. Occupancy and shared sector exits remain global.
 * Profiles only replace NONEMPTY sectors; allocation is pure and region-bounded. */
public final class NetherMegaBiomes {
	private NetherMegaBiomes() {}
	public enum Family { SMALL, EXTRA_SMALL;
		static final Codec<Family> CODEC = Codec.STRING.comapFlatMap(s -> {
			try { return DataResult.success(valueOf(s.toUpperCase(Locale.ROOT))); }
			catch (IllegalArgumentException ex) { return DataResult.error(() -> "Unknown layout_family: " + s); }
		}, f -> f.name().toLowerCase(Locale.ROOT));
	}

	/** Optional rule groups inherit the default biome; an override replaces its group. */
	public record Profile(double weight, int minSectors, int maxSectors, Family layoutFamily,
		boolean sparsePaths, boolean elongated, double junctionPenalty, double cellPenalty, double variation,
		Optional<NetherMegaConfig.Layout> layout, Optional<NetherMegaConfig.Platforms> platforms,
		Optional<NetherMegaConfig.Foundations> foundations, Optional<ResourceLocation> onlyFoundation,
		Optional<String> architectureSet, Optional<String> architectureVariant) {
		public static final Profile DEFAULT = builder().build();
		public static final Profile PATHWAYS = builder().weight(.35).size(5, 20).family(Family.EXTRA_SMALL)
			.sparsePaths(10, 1, 1.5).platforms(new NetherMegaConfig.Platforms(Map.of(), 0, 0, 0, 4, 0))
			.onlyFoundation(ResourceLocation.fromNamespaceAndPath("overcharged", "nether_megastructure/base/pillars_9/pillars_9")).build();
		public static final Profile OLD_CITY = builder().weight(.35).size(1, 3).family(Family.SMALL)
			.sparsePaths(10, 1, 1.5).layout(new NetherMegaConfig.Layout(6, .12, .04, .04, .08, .65, .20, 0))
			.platforms(new NetherMegaConfig.Platforms(Map.of(), 0, 0, 0, 4, 0)).build();
		public static final Profile PIPES = builder().weight(.55).size(20, 40).family(Family.EXTRA_SMALL)
			.sparsePaths(40, 1, .25).elongated().platforms(new NetherMegaConfig.Platforms(Map.of(), 0, 0, 0, 4, 0))
			.onlyFoundation(ResourceLocation.fromNamespaceAndPath("overcharged", "nether_megastructure/base/pillars_9/pillars_9"))
			.architecture("pipes", "pipe").build();
		public static final Codec<Profile> CODEC = RecordCodecBuilder.<Profile>create(i -> i.group(
			Codec.doubleRange(0, 1000).optionalFieldOf("weight", 0.0).forGetter(Profile::weight),
			Codec.intRange(1, 256).optionalFieldOf("min_sectors", 5).forGetter(Profile::minSectors),
			Codec.intRange(1, 256).optionalFieldOf("max_sectors", 20).forGetter(Profile::maxSectors),
			Family.CODEC.optionalFieldOf("layout_family", Family.SMALL).forGetter(Profile::layoutFamily),
			Codec.BOOL.optionalFieldOf("sparse_paths", false).forGetter(Profile::sparsePaths),
			Codec.BOOL.optionalFieldOf("elongated", false).forGetter(Profile::elongated),
			Codec.doubleRange(0, 100).optionalFieldOf("junction_penalty", 10.0).forGetter(Profile::junctionPenalty),
			Codec.doubleRange(0, 100).optionalFieldOf("cell_penalty", 1.0).forGetter(Profile::cellPenalty),
			Codec.doubleRange(0, 100).optionalFieldOf("variation", 1.5).forGetter(Profile::variation),
			NetherMegaConfig.Layout.CODEC.optionalFieldOf("layout").forGetter(Profile::layout),
			NetherMegaConfig.Platforms.CODEC.optionalFieldOf("platforms").forGetter(Profile::platforms),
			NetherMegaConfig.Foundations.CODEC.optionalFieldOf("foundations").forGetter(Profile::foundations),
			ResourceLocation.CODEC.optionalFieldOf("only_foundation").forGetter(Profile::onlyFoundation),
			Codec.STRING.optionalFieldOf("architecture_set").forGetter(Profile::architectureSet),
			Codec.STRING.optionalFieldOf("architecture_variant").forGetter(Profile::architectureVariant)
		).apply(i, Profile::new)).validate(p -> {
			if (p.minSectors > p.maxSectors) return DataResult.error(() -> "min_sectors must be <= max_sectors");
			if (p.layoutFamily == Family.EXTRA_SMALL && p.onlyFoundation.isEmpty()) return DataResult.error(() -> "extra_small requires only_foundation with a narrow capital (e.g. pillars_9)");
			if (p.architectureSet.isPresent() != p.architectureVariant.isPresent()
				|| p.architectureSet.stream().anyMatch(v -> !v.matches("[a-z0-9_]+"))
				|| p.architectureVariant.stream().anyMatch(v -> !v.matches("[a-z0-9_]+")))
				return DataResult.error(() -> "architecture_set and architecture_variant must be supplied together with valid names");
			return DataResult.success(p);
		});
		public static Builder builder() { return new Builder(); }
		NetherMegaConfig.Layout layout(NetherMegaConfig c) { return layout.orElse(c.layout()); }
		NetherMegaConfig.Platforms platforms(NetherMegaConfig c) { return platforms.orElse(c.platforms()); }
		NetherMegaConfig.Foundations foundations(NetherMegaConfig c) { return foundations.orElse(c.foundations()); }
		// Narrow prototypes have no stairs/full platform. Inheriting the default
		// platform chances must not accidentally place a 48-wide platform in them.
		boolean allowsPlatforms() { return layoutFamily == Family.SMALL; }
	}

	public static final class Builder {
		private double weight, junction = 10, cells = 1, variation = 1.5;
		private int min = 5, max = 20;
		private Family family = Family.SMALL;
		private boolean sparse, elongated;
		private Optional<NetherMegaConfig.Layout> layout = Optional.empty();
		private Optional<NetherMegaConfig.Platforms> platforms = Optional.empty();
		private Optional<NetherMegaConfig.Foundations> foundations = Optional.empty();
		private Optional<ResourceLocation> only = Optional.empty();
		private Optional<String> architectureSet = Optional.empty(), architectureVariant = Optional.empty();
		public Builder weight(double v) { weight = v; return this; }
		public Builder size(int a, int b) { min = a; max = b; return this; }
		public Builder family(Family v) { family = v; return this; }
		public Builder sparsePaths(double junction, double cells, double variation) { sparse = true; this.junction = junction; this.cells = cells; this.variation = variation; return this; }
		public Builder elongated() { elongated = true; sparse = true; return this; }
		public Builder layout(NetherMegaConfig.Layout v) { layout = Optional.of(v); return this; }
		public Builder platforms(NetherMegaConfig.Platforms v) { platforms = Optional.of(v); return this; }
		public Builder foundations(NetherMegaConfig.Foundations v) { foundations = Optional.of(v); return this; }
		public Builder onlyFoundation(ResourceLocation v) { only = Optional.of(v); return this; }
		public Builder architecture(String set, String variant) { architectureSet = Optional.of(set); architectureVariant = Optional.of(variant); return this; }
		public Profile build() {
			if (weight < 0 || weight > 1000 || !Double.isFinite(weight) || min < 1 || max < min || max > 256
				|| !validScore(junction) || !validScore(cells) || !validScore(variation) || (family == Family.EXTRA_SMALL && only.isEmpty()))
				throw new IllegalArgumentException("Invalid biome profile");
			if (architectureSet.isPresent() != architectureVariant.isPresent()
				|| architectureSet.stream().anyMatch(v -> !v.matches("[a-z0-9_]+"))
				|| architectureVariant.stream().anyMatch(v -> !v.matches("[a-z0-9_]+"))) throw new IllegalArgumentException("Invalid architecture override");
			return new Profile(weight, min, max, family, sparse, elongated, junction, cells, variation,
				layout, platforms, foundations, only, architectureSet, architectureVariant);
		}
		private static boolean validScore(double v) { return Double.isFinite(v) && v >= 0 && v <= 100; }
	}

	public record Settings(int regionSectors, Map<String, Profile> profiles) {
		public static final Settings DEFAULT = new Settings(32, Map.of("pathways", Profile.PATHWAYS, "old_city", Profile.OLD_CITY, "pipes", Profile.PIPES));
		public static final Settings DISABLED = new Settings(32, Map.of());
		public Settings { profiles = Collections.unmodifiableMap(new TreeMap<>(profiles)); }
		public static final Codec<Settings> CODEC = RecordCodecBuilder.<Settings>create(i -> i.group(
			Codec.intRange(8, 64).optionalFieldOf("region_sectors", 32).forGetter(Settings::regionSectors),
			Codec.unboundedMap(Codec.STRING, Profile.CODEC).optionalFieldOf("profiles", DEFAULT.profiles).forGetter(Settings::profiles)
		).apply(i, Settings::new)).validate(s -> {
			if (s.profiles.size() > 32) return DataResult.error(() -> "At most 32 structure biome profiles are supported");
			for (var e : s.profiles.entrySet()) {
				if (e.getKey().equals("default") || !e.getKey().matches("[a-z0-9_/-]+")) return DataResult.error(() -> "Invalid/reserved biome profile name: " + e.getKey());
				if (e.getValue().maxSectors > (s.regionSectors - 2) * (s.regionSectors - 2)) return DataResult.error(() -> "Biome patch cannot fit in its allocation region");
			}
			return DataResult.success(s);
		});
		Profile profile(String name) { return profiles.getOrDefault(name, Profile.DEFAULT); }
	}

	/** Disjoint connected patches with a one-sector boundary guard. The expected
	 * area budget is relative to ALL nonempty sectors, including the guard.
	 * Shape-specific profiles can request a strict, self-avoiding elongated chain. */
	static final class MapPlanner {
		private final long seed;
		private final NetherMegaConfig config;
		private final Map<Pos, Map<Pos, Assignment>> regions = new LinkedHashMap<>(16, .75f, true);
		MapPlanner(long seed, NetherMegaConfig config) { this.seed = seed; this.config = config; }
		synchronized String biome(int x, int z) {
			return assignment(x, z).name;
		}
		synchronized Pos zone(int x, int z) { return assignment(x, z).root; }
		private Assignment assignment(int x, int z) {
			if (config.biomes().profiles().isEmpty()) return new Assignment("default", new Pos(0, 0));
			int span = config.biomes().regionSectors();
			Pos region = new Pos(Math.floorDiv(x, span), Math.floorDiv(z, span));
			var map = regions.get(region);
			if (map == null) {
				map = build(region);
				if (regions.size() >= 64) regions.remove(regions.keySet().iterator().next());
				regions.put(region, map);
			}
			return map.getOrDefault(new Pos(x, z), new Assignment("default", region));
		}
		private Map<Pos, Assignment> build(Pos region) {
			int span = config.biomes().regionSectors(), ox = region.x * span, oz = region.z * span, occupied = 0;
			Set<Pos> available = new LinkedHashSet<>();
			for (int z = 0; z < span; z++) for (int x = 0; x < span; x++) {
				if (NetherMegaStructure.isEmptySector(seed, ox + x, oz + z, config.layout())) continue;
				occupied++;
				if (x > 0 && x < span - 1 && z > 0 && z < span - 1) available.add(new Pos(ox + x, oz + z));
			}
			Random random = new Random(NetherMegaStructure.mix(seed ^ 0x42494F4D455F4D50L, region.x, region.z));
			Map<Pos, Assignment> result = new HashMap<>();
			var profiles = new ArrayList<>(config.biomes().profiles().entrySet());
			double totalWeight = 1 + profiles.stream().mapToDouble(e -> e.getValue().weight).sum();
			Collections.shuffle(profiles, random);
			profiles.sort(Comparator.comparing((Map.Entry<String, Profile> e) -> !e.getValue().elongated));
			for (var entry : profiles) {
				Profile p = entry.getValue();
				double expectedPatches = occupied * (p.weight / totalWeight) / ((p.minSectors + p.maxSectors) * .5);
				int count = (int) Math.floor(expectedPatches) + (random.nextDouble() < expectedPatches % 1 ? 1 : 0);
				for (int patch = 0; patch < count; patch++) {
					int target = p.minSectors + random.nextInt(p.maxSectors - p.minSectors + 1);
					var candidates = new ArrayList<>(available); Collections.shuffle(candidates, random);
					int attempts = p.elongated ? 12 : 64;
					for (int attempt = 0; attempt < Math.min(attempts, candidates.size()); attempt++) {
						Set<Pos> grown = p.elongated ? growElongated(candidates.get(attempt), target, available, random)
							: grow(candidates.get(attempt), target, available, random);
						if (grown.size() != target) continue; // No undersized fragments.
						Pos root = grown.stream().min(Comparator.comparingInt(Pos::z).thenComparingInt(Pos::x)).orElseThrow();
						for (Pos pos : grown) {
							result.put(pos, new Assignment(entry.getKey(), root)); available.remove(pos);
							for (var side : NetherMegaPlanner.SIDES) available.remove(new Pos(pos.x + side.getStepX(), pos.z + side.getStepZ()));
						}
						break;
					}
				}
			}
			return Map.copyOf(result);
		}
		private Set<Pos> grow(Pos root, int target, Set<Pos> available, Random random) {
			Set<Pos> grown = new LinkedHashSet<>(); grown.add(root);
			List<Pos> frontier = new ArrayList<>(); Set<Pos> queued = new HashSet<>();
			addFrontier(root, available, frontier, queued); queued.add(root);
			while (grown.size() < target && !frontier.isEmpty()) {
				Pos next = frontier.remove(random.nextInt(frontier.size()));
				if (!grown.add(next)) continue;
				addFrontier(next, available, frontier, queued);
			}
			return grown;
		}
		private Set<Pos> growElongated(Pos root, int target, Set<Pos> available, Random random) {
			Set<Pos> best = Set.of(root);
			for (int trial = 0; trial < 4; trial++) {
				LinkedHashSet<Pos> path = new LinkedHashSet<>(); path.add(root);
				Pos current = root, previous = null;
				while (path.size() < target) {
					List<Pos> choices = new ArrayList<>();
					for (var side : NetherMegaPlanner.SIDES) {
						Pos next = new Pos(current.x + side.getStepX(), current.z + side.getStepZ());
						if (!available.contains(next) || path.contains(next)) continue;
						int contacts = 0; for (var neighbourSide : NetherMegaPlanner.SIDES)
							if (path.contains(new Pos(next.x + neighbourSide.getStepX(), next.z + neighbourSide.getStepZ()))) contacts++;
						if (contacts == 1) choices.add(next);
					}
					if (choices.isEmpty()) break;
					Pos oldPrevious = previous, oldCurrent = current;
					Map<Pos, Double> order = new HashMap<>();
					for (Pos next : choices) order.put(next, random.nextDouble()
						- (oldPrevious != null && next.x - oldCurrent.x == oldCurrent.x - oldPrevious.x
							&& next.z - oldCurrent.z == oldCurrent.z - oldPrevious.z ? .58 : 0));
					choices.sort(Comparator.comparingDouble(order::get));
					previous = current; current = choices.get(0); path.add(current);
				}
				if (path.size() > best.size()) best = Set.copyOf(path);
				if (path.size() == target) return path;
			}
			return best;
		}
		private void addFrontier(Pos p, Set<Pos> available, List<Pos> frontier, Set<Pos> queued) {
			for (var side : NetherMegaPlanner.SIDES) {
				Pos n = new Pos(p.x + side.getStepX(), p.z + side.getStepZ());
				if (available.contains(n) && queued.add(n)) frontier.add(n);
			}
		}
	}
	record Pos(int x, int z) {}
	private record Assignment(String name, Pos root) {}
}
