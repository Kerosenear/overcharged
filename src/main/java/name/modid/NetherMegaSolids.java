package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

import java.util.*;

/** Composes every connected platform foundation from one 48x47x48 core and one
 * sparse facade pattern. Source templates are immutable. */
final class NetherMegaSolids {
	static final net.minecraft.resources.ResourceLocation FULL = NetherMegaPlanner.base("solid_full");
	static final net.minecraft.resources.ResourceLocation PATTERN = NetherMegaPlanner.base("solid_pattern_1");
	private static final Map<StructureTemplate, Map<Key, StructureTemplate>> CACHE = new WeakHashMap<>();
	private NetherMegaSolids() {}

	/** East/south overflow is nine chunks from a sector's NW start, beyond
	 * vanilla's eight-chunk reference radius. The receiving sector owns a copy
	 * of this one-block strip, even when that sector itself is empty. */
	static StructureTemplate overflow(StructureTemplate foundation, int side) {
		if (side != 1 && side != 2) throw new IllegalArgumentException("Only east/south overflow needs a proxy");
		var blocks = NetherMegaSupports.solidBlocks(foundation).stream()
			.filter(b -> side == 1 ? b.pos().getX() == 49 : b.pos().getZ() == 49)
			.map(b -> new StructureBlockInfo(b.pos().offset(side == 1 ? -49 : -1,0,side == 1 ? -1 : -49),b.state(),b.nbt())).toList();
		return NetherMegaSupports.encode(blocks,side == 1 ? 1 : 48,foundation.getSize().getY(),side == 1 ? 48 : 1);
	}

	static StructureTemplate template(StructureTemplate full, StructureTemplate pattern, int mask) {
		if (full.getSize().getX() != 48 || full.getSize().getY() != 47 || full.getSize().getZ() != 48)
			throw new IllegalArgumentException("solid_full must be exactly 48x47x48");
		if (pattern.getSize().getX() != 48 || pattern.getSize().getY() != 47 || pattern.getSize().getZ() != 2)
			throw new IllegalArgumentException("solid_pattern_1 must be exactly 48x47x2");
		Key key = new Key(pattern, mask);
		synchronized (CACHE) {
			return CACHE.computeIfAbsent(full, ignored -> new HashMap<>()).computeIfAbsent(key, ignored -> build(full, pattern, mask));
		}
	}

	private static StructureTemplate build(StructureTemplate full, StructureTemplate pattern, int mask) {
		Map<BlockPos, StructureBlockInfo> blocks = new LinkedHashMap<>();
		for (var block : NetherMegaSupports.solidBlocks(full)) blocks.put(block.pos(), block);
		List<StructureBlockInfo> facade = NetherMegaSupports.blocks(pattern, true);
		for (int side = 0; side < NetherMegaPlanner.SIDES.length; side++) {
			// solidMask names the neighbouring solid participants. The authored
			// facade belongs on exposed sides, i.e. the inverse of that mask.
			if ((mask & 1 << side) != 0) continue;
			Rotation rotation = NetherMegaStructure.rotationForPorts(1, 1 << side);
			// The NBT is sparse: absent voxels are the cutout, not explicit air.
			// Clear the complete pattern slab first, so the full core cannot fill
			// the relief's absent voxels on any of the four faces.
			for (int x = 0; x < 48; x++) for (int y = 0; y < 47; y++) for (int z = -1; z < 1; z++)
				blocks.remove(NetherMegaStructure.rotateCellOrigin(new BlockPos(x, y, z), rotation));
			for (var block : facade) {
				BlockPos pos = NetherMegaStructure.rotateCellOrigin(block.pos().offset(0,0,-1), rotation);
				if (block.state().isAir()) blocks.remove(pos);
				else if (!block.state().is(Blocks.STRUCTURE_VOID) && !block.state().is(Blocks.STRUCTURE_BLOCK)) {
					var state = block.state().rotate(rotation);
					blocks.put(pos, new StructureBlockInfo(pos, state, block.nbt()));
				}
			}
		}
		// Shared faces are structural joints, including the corners where an
		// exposed facade meets them. They must never inherit a relief cutout.
		for (int side = 0; side < 4; side++) if ((mask & 1 << side) != 0)
			for (int along = 0; along < 48; along++) for (int y = 0; y < 47; y++) {
				BlockPos p = NetherMegaStructure.rotateCellOrigin(new BlockPos(along, y, 0), NetherMegaStructure.rotationForPorts(1, 1 << side));
				blocks.put(p, new StructureBlockInfo(p, Blocks.NETHER_BRICKS.defaultBlockState(), null));
			}
		// Normalize the -1..48 facade envelope; the piece origin shifts back by
		// one block so the 48-square load-bearing core keeps its world position.
		return NetherMegaSupports.encode(blocks.values().stream().map(b -> new StructureBlockInfo(b.pos().offset(1,0,1),b.state(),b.nbt())).toList(),50,47,50);
	}
	private record Key(StructureTemplate pattern, int mask) {}
}
