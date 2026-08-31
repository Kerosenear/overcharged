package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;
import java.util.function.Predicate;

/** Alley planters are atomic decor, not independent floating foliage blocks. */
final class NetherMegaTrees {
	static List<Set<BlockPos>> groups(Collection<StructureBlockInfo> source) {
		Map<BlockPos, StructureBlockInfo> blocks = new HashMap<>();
		for (var b : source) blocks.put(b.pos(), b);
		List<Set<BlockPos>> result = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		for (var b : source) if (b.state().is(Blocks.NETHERRACK)) {
			Set<BlockPos> group = new HashSet<>(); ArrayDeque<BlockPos> queue = new ArrayDeque<>(); queue.add(b.pos());
			while (!queue.isEmpty()) {
				BlockPos p = queue.remove(); var info = blocks.get(p);
				if (info == null || !treeMaterial(info) || !seen.add(p)) continue;
				group.add(p); for (Direction d : Direction.values()) queue.add(p.relative(d));
			}
			if (!group.isEmpty()) result.add(group);
		}
		return result;
	}
	private static boolean treeMaterial(StructureBlockInfo b) {
		return b.state().is(Blocks.NETHERRACK) || b.state().is(Blocks.CRIMSON_HYPHAE)
			|| b.state().is(Blocks.NETHER_WART_BLOCK) || b.state().is(Blocks.CRIMSON_TRAPDOOR);
	}
	static void clearIntersecting(Map<BlockPos, StructureBlockInfo> blocks, Predicate<BlockPos> cut) {
		for (var tree : groups(blocks.values())) if (tree.stream().anyMatch(cut)) tree.forEach(blocks::remove);
	}
	static void expandDamage(Collection<StructureBlockInfo> source, Set<BlockPos> removed) {
		for (var tree : groups(source)) if (tree.stream().anyMatch(removed::contains)) removed.addAll(tree);
	}
}
