package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;

/** A broken pillar occupying an empty module slot beside a ruined zone. */
public final class NetherMegaRemnants {
	public record Settings(double chance, int minTop, int maxTop) {
		public static final Settings DEFAULT = new Settings(.20, 29, 37);
		public static final Codec<Settings> CODEC = RecordCodecBuilder.<Settings>create(i -> i.group(
			Codec.doubleRange(0, 1).optionalFieldOf("chance", .20).forGetter(Settings::chance),
			Codec.intRange(28, 43).optionalFieldOf("min_top_y", 29).forGetter(Settings::minTop),
			Codec.intRange(28, 43).optionalFieldOf("max_top_y", 37).forGetter(Settings::maxTop)
		).apply(i, Settings::new)).validate(s -> s.minTop <= s.maxTop ? com.mojang.serialization.DataResult.success(s)
			: com.mojang.serialization.DataResult.error(() -> "Remnant min_top_y must not exceed max_top_y"));
	}
	record Spec(ResourceLocation template, long seed, int top, int zoneX, int zoneZ) {
		CompoundTag save() { var t = new CompoundTag(); t.putInt("Version", 1); t.putString("Template", template.toString()); t.putLong("Seed", seed);
			t.putInt("Top", top); t.putInt("ZoneX", zoneX); t.putInt("ZoneZ", zoneZ); return t; }
		static Spec load(CompoundTag t) { return new Spec(ResourceLocation.parse(t.getString("Template")), t.getLong("Seed"), t.getInt("Top"), t.getInt("ZoneX"), t.getInt("ZoneZ")); }
	}
	static Spec plan(long seed, NetherMegaPlanner planner, NetherMegaConfig config, int x, int z) {
		if (planner.tile(x, z) != null || NetherMegaStructure.isEmptySector(seed, Math.floorDiv(x, 3), Math.floorDiv(z, 3), config.layout())) return null;
		long key = NetherMegaStructure.mix(seed ^ 0x52554D50494C4C52L, x, z); Random random = new Random(key);
		if (random.nextDouble() >= config.remnants().chance) return null;
		List<NetherMegaPlanner.Cell> owners = new ArrayList<>(); var cell = new NetherMegaPlanner.Cell(x, z);
		for (Direction d : NetherMegaPlanner.SIDES) {
			var n = cell.neighbour(d); var a = planner.architecture(n.x(), n.z());
			if (a != null && a.zoneRuined() && planner.sameBiomeInstance(cell, n)) owners.add(n);
		}
		if (owners.isEmpty()) return null;
		owners.sort(Comparator.<NetherMegaPlanner.Cell>comparingLong(p -> NetherMegaStructure.mix(key, p.x(), p.z())).thenComparingInt(NetherMegaPlanner.Cell::x).thenComparingInt(NetherMegaPlanner.Cell::z));
		var owner = owners.get(0); var a = planner.architecture(owner.x(), owner.z()); var f = planner.foundation(owner.x(), owner.z());
		if (f == null) f = planner.roomFoundation(owner.x(), owner.z());
		return new Spec(f.template(), key, config.remnants().minTop + random.nextInt(config.remnants().maxTop - config.remnants().minTop + 1), a.districtX(), a.districtZ());
	}
	static StructureTemplate template(StructureTemplate source, Spec spec) {
		Map<BlockPos, StructureBlockInfo> keep = new LinkedHashMap<>(); int ox = (48 - source.getSize().getX()) / 2, oz = (48 - source.getSize().getZ()) / 2;
		for (var b : NetherMegaSupports.solidBlocks(source)) {
			BlockPos p = b.pos().offset(ox, 0, oz);
			int cutoff = spec.top - (int) Math.floorMod(NetherMegaStructure.mix(spec.seed, p.getX(), p.getZ()), 4);
			if (p.getY() <= cutoff) keep.put(p, new StructureBlockInfo(p, b.state(), b.nbt()));
		}
		// Cutting an arch may detach its other end; retain only rooted masonry.
		Set<BlockPos> rooted = new HashSet<>(); ArrayDeque<BlockPos> q = new ArrayDeque<>();
		for (BlockPos p : keep.keySet()) if (p.getY() == 0) q.add(p);
		while (!q.isEmpty()) { BlockPos p = q.remove(); if (!rooted.add(p)) continue;
			for (Direction d : Direction.values()) if (keep.containsKey(p.relative(d)) && !rooted.contains(p.relative(d))) q.add(p.relative(d)); }
		keep.keySet().retainAll(rooted);
		if (keep.keySet().stream().mapToInt(BlockPos::getY).max().orElse(0) < 26) throw new IllegalStateException("Remnant failed to rise above lava");
		return NetherMegaSupports.encode(List.copyOf(keep.values()), spec.top + 1);
	}
}
