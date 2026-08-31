package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/** Thin, finite, kinked fracture sheets plus independently configurable speckles.
 * Intersections with floors and walls form coherent lines; the same world-space
 * field is used on every piece, on either side of a chunk/sector boundary. */
public final class NetherMegaCracks extends StructureProcessor {
	public static final MapCodec<NetherMegaCracks> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Codec.LONG.fieldOf("seed").forGetter(c -> c.seed),
		NetherMegaConfig.Cracks.CODEC.fieldOf("settings").forGetter(c -> c.config)
	).apply(i, NetherMegaCracks::get));
	private static final Map<Key, NetherMegaCracks> FIELDS = new LinkedHashMap<>();
	private final long seed;
	private final NetherMegaConfig.Cracks config;
	private final Map<Section, List<Fracture>> sections = new ConcurrentHashMap<>();

	private NetherMegaCracks(long seed, NetherMegaConfig.Cracks config) { this.seed = seed; this.config = config; }
	static synchronized NetherMegaCracks get(long seed, NetherMegaConfig.Cracks config) {
		Key key = new Key(seed, config);
		if (!FIELDS.containsKey(key) && FIELDS.size() >= 8) FIELDS.remove(FIELDS.keySet().iterator().next());
		return FIELDS.computeIfAbsent(key, ignored -> new NetherMegaCracks(seed, config));
	}

	@Override
	public StructureBlockInfo processBlock(LevelReader level, BlockPos origin, BlockPos pivot,
		StructureBlockInfo original, StructureBlockInfo current, StructurePlaceSettings settings) {
		BlockState state = apply(current.pos(), current.state());
		return state == current.state() ? current : new StructureBlockInfo(current.pos(), state, current.nbt());
	}
	@Override protected StructureProcessorType<?> getType() { return Overcharged.NETHER_MEGA_CRACK_PROCESSOR_TYPE; }

	BlockState apply(BlockPos worldPos, BlockState state) {
		// No cracked stair/wall variant exists: never turn a shaped block into a cube.
		return state.is(Blocks.NETHER_BRICKS) && isCracked(worldPos.getX(), worldPos.getY(), worldPos.getZ())
			? Blocks.CRACKED_NETHER_BRICKS.defaultBlockState() : state;
	}

	boolean isCracked(int x, int y, int z) {
		if (!config.enabled()) return false;
		long noise = NetherMegaStructure.mix(NetherMegaStructure.mix(seed ^ 0x435241434B4E4F49L, x, z), y, 0);
		if ((noise >>> 11) * 0x1.0p-53 < config.noiseChance()) return true;
		if (config.density() == 0) return false;
		if (sections.size() > 2048) sections.clear(); // geometry is deterministic after eviction
		Section section = new Section(Math.floorDiv(x, 16), Math.floorDiv(y, 16), Math.floorDiv(z, 16));
		for (Fracture f : sections.computeIfAbsent(section, this::nearby)) {
			if (f.contains(x + .5, y + .5, z + .5, config.width())) return true;
		}
		return false;
	}

	private List<Fracture> nearby(Section s) {
		// Conservative bound includes finite length, branches, tilt and meander at
		// both ends of this section. This lookup cannot truncate a crack at a seam.
		double tilt = Math.max(Math.abs(s.y * 16 - 32), Math.abs(s.y * 16 + 16 - 32)) * .38;
		double reach = config.length() * .9 + tilt + 4 + config.width() * 2;
		int minX = (int) Math.floor((s.x * 16 - reach) / config.spacing());
		int maxX = (int) Math.floor((s.x * 16 + 16 + reach) / config.spacing());
		int minZ = (int) Math.floor((s.z * 16 - reach) / config.spacing());
		int maxZ = (int) Math.floor((s.z * 16 + 16 + reach) / config.spacing());
		List<Fracture> found = new ArrayList<>();
		for (int z = minZ; z <= maxZ; z++) for (int x = minX; x <= maxX; x++) {
			Random random = new Random(NetherMegaStructure.mix(seed ^ 0x435241434B5F5631L, x, z));
			if (random.nextDouble() >= config.density()) continue;
			double cx = (x + .3 + random.nextDouble() * .4) * config.spacing();
			double cz = (z + .3 + random.nextDouble() * .4) * config.spacing();
			// Avoid axis-parallel sheets, which would read as broad patches on walls.
			double angle = Math.PI / 4 + (random.nextDouble() - .5) * .36 + random.nextInt(4) * Math.PI / 2;
			double slope = (.18 + random.nextDouble() * .20) * (random.nextBoolean() ? 1 : -1);
			double half = config.length() * (.375 + random.nextDouble() * .25);
			double branch = random.nextDouble() < config.branchChance() ? (.30 + random.nextDouble() * .16) * (random.nextBoolean() ? 1 : -1) : 0;
			found.add(new Fracture(cx, cz, Math.cos(angle), Math.sin(angle), slope, half, branch, random.nextLong()));
		}
		return List.copyOf(found);
	}

	CompoundTag save() {
		// Store even default values: a later release may change codec defaults,
		// but must not change fractures in a partly generated, saved start.
		CompoundTag settings = new CompoundTag();
		settings.putBoolean("enabled", config.enabled());
		settings.putInt("spacing_blocks", config.spacing());
		settings.putDouble("density", config.density());
		settings.putDouble("length_blocks", config.length());
		settings.putDouble("width_blocks", config.width());
		settings.putDouble("branch_chance", config.branchChance());
		settings.putDouble("noise_chance", config.noiseChance());
		CompoundTag result = new CompoundTag();
		result.putLong("seed", seed);
		result.put("settings", settings);
		return result;
	}
	static NetherMegaCracks load(CompoundTag tag) {
		// Old starts used fractures only. Never add new noise in their ungenerated chunks.
		CompoundTag saved = tag.copy();
		if (!saved.getCompound("settings").contains("noise_chance")) saved.getCompound("settings").putDouble("noise_chance", 0);
		return CODEC.codec().parse(NbtOps.INSTANCE, saved).getOrThrow();
	}
	void clearCache() { sections.clear(); }

	private record Fracture(double x, double z, double nx, double nz, double slope, double half, double branch, long salt) {
		boolean contains(double px, double py, double pz, double width) {
			double dx = px - x, dz = pz - z, t = -nz * dx + nx * dz;
			if (Math.abs(t) > half) return false;
			double n = nx * dx + nz * dz - slope * (py - 32);
			// Cheap rejection before evaluating the smooth, coarse-grained bends.
			if (Math.abs(n) > 3 + half * Math.abs(branch) + width) return false;
			double bend = bend(t, py);
			double tip = Math.min(1, (half - Math.abs(t)) / 3);
			if (Math.abs(n - bend) <= width * .5 * (.55 + .45 * tip)) return true;
			if (branch == 0) return false;
			double start = -half * .25, progress = t - start, length = half * .9;
			if (progress < 0 || progress > length) return false;
			// Shares its exact root with the main fracture, then tapers to a tip.
			double root = bend(start, py);
			double branchBend = root + progress * branch + .35 * (bend - root);
			return Math.abs(n - branchBend) <= width * .42 * (1 - .6 * progress / length);
		}
		private double bend(double t, double y) {
			return 1.35 * wave(t + y * .31, 7.0, salt) + .65 * wave(t - y * .23, 3.7, salt ^ 0x51A7L);
		}
		private static double wave(double value, double scale, long salt) {
			double coordinate = value / scale;
			int a = (int) Math.floor(coordinate);
			double blend = coordinate - a;
			blend = blend * blend * (3 - 2 * blend);
			double left = (NetherMegaStructure.mix(salt, a, 0) >>> 11) * 0x1.0p-52 - 1;
			double right = (NetherMegaStructure.mix(salt, a + 1, 0) >>> 11) * 0x1.0p-52 - 1;
			return left + (right - left) * blend;
		}
	}
	private record Section(int x, int y, int z) {}
	private record Key(long seed, NetherMegaConfig.Cracks config) {}
}
