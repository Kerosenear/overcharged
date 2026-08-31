package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

import java.util.*;

/** Seeded derived geometry for context-decor pieces. Authored NBT remains the
 * immutable shape/design source; the saved Variant recreates the same result. */
final class NetherMegaDecorGeometry {
	private static final int[] COLUMN_STARTS = {4, 13, 22, 31, 40};
	private static final Map<StructureTemplate, Map<NetherMegaDecor.Variant, StructureTemplate>> CACHE = new WeakHashMap<>();
	private NetherMegaDecorGeometry() {}

	static StructureTemplate template(StructureTemplate source, NetherMegaDecor.Variant variant) {
		if (variant == null) return source;
		synchronized (CACHE) {
			return CACHE.computeIfAbsent(source, ignored -> new HashMap<>())
				.computeIfAbsent(variant, ignored -> build(source, variant));
		}
	}
	private static StructureTemplate build(StructureTemplate source, NetherMegaDecor.Variant variant) {
		if (!variant.kind().equals("thick_columns_holes")) throw new IllegalArgumentException("Unknown decor geometry " + variant.kind());
		if (source.getSize().getX() != 6 || source.getSize().getY() != 19 || source.getSize().getZ() != 48)
			throw new IllegalArgumentException("thick_columns must remain 6x19x48");
		Map<BlockPos, StructureBlockInfo> blocks = new LinkedHashMap<>();
		for (var block : NetherMegaSupports.solidBlocks(source)) blocks.put(block.pos(), block);
		// The two authored holes define the 1x2x3 motif. Restore every column
		// shaft first, then place one independently seeded copy in each band.
		for (int start : COLUMN_STARTS) for (int z = start; z < start + 3; z++) for (int y = 0; y < 16; y++) for (int x = 0; x < 6; x++) {
			BlockPos pos = new BlockPos(x, y, z);
			blocks.putIfAbsent(pos, new StructureBlockInfo(pos, Blocks.NETHER_BRICKS.defaultBlockState(), null));
		}
		Random random = new Random(variant.seed());
		for (int start : COLUMN_STARTS) {
			int holeX = 1 + random.nextInt(4), holeY = random.nextInt(14);
			for (int z = start; z < start + 3; z++) for (int y = holeY; y < holeY + 2; y++) blocks.remove(new BlockPos(holeX, y, z));
		}
		return NetherMegaSupports.encode(List.copyOf(blocks.values()), 19);
	}
}
