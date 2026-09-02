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
	static final int PATTERN_RAISE=2;
	static final net.minecraft.resources.ResourceLocation FULL = NetherMegaPlanner.base("solid_full");
	static final net.minecraft.resources.ResourceLocation PATTERN = NetherMegaPlanner.base("solid_pattern_1");
	static final net.minecraft.resources.ResourceLocation PATTERN_TWO = NetherMegaPlanner.base("solid_pattern_2");
	static net.minecraft.resources.ResourceLocation pattern(int variant) { return variant==2 ? PATTERN_TWO : PATTERN; }
	static int choosePattern(long seed,int x,int z) { return (NetherMegaStructure.mix(seed ^ 0x534F4C4944504154L,x,z)&1)==0 ? 1 : 2; }
	private static final Map<StructureTemplate, Map<Key, StructureTemplate>> CACHE = new WeakHashMap<>();
	private NetherMegaSolids() {}

	/** East/south overflow is nine chunks from a sector's NW start, beyond
	 * vanilla's eight-chunk reference radius. The receiving sector owns a copy
	 * of this one- or two-block strip, even when that sector itself is empty. */
	static StructureTemplate overflow(StructureTemplate foundation, int side) {
		if (side != 1 && side != 2) throw new IllegalArgumentException("Only east/south overflow needs a proxy");
		int padding=(foundation.getSize().getX()-48)/2, edge=48+padding;
		var blocks = NetherMegaSupports.solidBlocks(foundation).stream()
			.filter(b -> side == 1 ? b.pos().getX() >= edge : b.pos().getZ() >= edge)
			.map(b -> new StructureBlockInfo(b.pos().offset(side == 1 ? -edge : -padding,0,side == 1 ? -padding : -edge),b.state(),b.nbt())).toList();
		return NetherMegaSupports.encode(blocks,side == 1 ? padding : 48,foundation.getSize().getY(),side == 1 ? 48 : padding);
	}

	static StructureTemplate template(StructureTemplate full, StructureTemplate pattern, int mask) {
		if (full.getSize().getX() != 48 || full.getSize().getY() != 47 || full.getSize().getZ() != 48)
			throw new IllegalArgumentException("solid_full must be exactly 48x47x48");
		if (pattern.getSize().getX() != 48 || pattern.getSize().getY() != 47 || pattern.getSize().getZ() < 2 || pattern.getSize().getZ() > 3)
			throw new IllegalArgumentException("solid patterns must be 48x47 and two or three blocks thick");
		Key key = new Key(pattern, mask);
		synchronized (CACHE) {
			return CACHE.computeIfAbsent(full, ignored -> new HashMap<>()).computeIfAbsent(key, ignored -> build(full, pattern, mask));
		}
	}

	private static StructureTemplate build(StructureTemplate full, StructureTemplate pattern, int mask) {
		int padding=pattern.getSize().getZ()-1;
		Map<BlockPos, StructureBlockInfo> blocks = new LinkedHashMap<>();
		for (var block : NetherMegaSupports.solidBlocks(full)) blocks.put(block.pos(), block);
		// Pattern 2 was authored facing +Z, opposite to pattern 1. Rotate its
		// coordinates AND states before applying the canonical outward -Z face.
		List<StructureBlockInfo> facade = NetherMegaSupports.blocks(pattern, true).stream().map(b -> padding==2
			? new StructureBlockInfo(new BlockPos(47-b.pos().getX(),b.pos().getY(),2-b.pos().getZ()),b.state().rotate(Rotation.CLOCKWISE_180),b.nbt()) : b).toList();
		for (int side = 0; side < NetherMegaPlanner.SIDES.length; side++) {
			// solidMask names the neighbouring solid participants. The authored
			// facade belongs on exposed sides, i.e. the inverse of that mask.
			if ((mask & 1 << side) != 0) continue;
			Rotation rotation = NetherMegaStructure.rotationForPorts(1, 1 << side);
			// The NBT is sparse: absent voxels are the cutout, not explicit air.
			// Clear the complete pattern slab first, so the full core cannot fill
			// the relief's absent voxels on any of the four faces.
			for (int x = 0; x < 48; x++) for (int y = PATTERN_RAISE; y < 47+PATTERN_RAISE; y++) for (int z = -padding; z < 1; z++)
				blocks.remove(NetherMegaStructure.rotateCellOrigin(new BlockPos(x, y, z), rotation));
			for (var block : facade) {
				BlockPos pos = NetherMegaStructure.rotateCellOrigin(block.pos().offset(0,PATTERN_RAISE,-padding), rotation);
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
		// Normalize the facade envelope; shift the piece origin back by the
		// pattern's overflow so the 48-square core keeps its world position.
		return NetherMegaSupports.encode(blocks.values().stream().map(b -> new StructureBlockInfo(b.pos().offset(padding,0,padding),b.state(),b.nbt())).toList(),48+2*padding,47+PATTERN_RAISE,48+2*padding);
	}
	private record Key(StructureTemplate pattern, int mask) {}
}
