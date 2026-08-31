package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import java.util.*;

/** Fits the current two-wide extra-small prototypes without changing their NBT.
 * Authored ports use lanes 23..24, centered on the ordinary 47-inclusive cell
 * pivot. Only the cropped corner needs a -2 translation before cell rotation. */
final class NetherMegaNarrowLayouts {
	private static final Map<StructureTemplate, Map<Rotation, StructureTemplate>> CACHE = new WeakHashMap<>();
	private NetherMegaNarrowLayouts() {}
	static ResourceLocation id(int mask) {
		var small = NetherMegaStructure.templateForMask(mask, false);
		return small.withPath(small.getPath().replace("_small", "_extra_small"));
	}
	static StructureTemplate template(StructureTemplate source, int mask) {
		Rotation rotation = NetherMegaStructure.rotationForMask(mask, null);
		synchronized (CACHE) {
			return CACHE.computeIfAbsent(source, ignored -> new EnumMap<>(Rotation.class))
				.computeIfAbsent(rotation, ignored -> build(source, mask, rotation));
		}
	}
	private static StructureTemplate build(StructureTemplate source, int mask, Rotation rotation) {
		int degree = Integer.bitCount(mask);
		boolean straight = degree == 1 || (degree == 2 && (mask == 5 || mask == 10));
		if (source.getSize().getY() != 1) throw new IllegalArgumentException("Extra-small floor prototypes must be one block thick");
		var blocks = NetherMegaSupports.solidBlocks(source);
		validatePorts(source, blocks, degree, straight);
		int offsetX = straight ? 23 : degree == 2 ? -2 : 0;
		int offsetZ = degree == 2 && !straight ? -2 : 0;
		List<StructureTemplate.StructureBlockInfo> fitted = new ArrayList<>();
		for (var block : blocks) {
			BlockPos canonical = block.pos().offset(offsetX, 0, offsetZ);
			if (canonical.getX() < 0 || canonical.getX() >= 48 || canonical.getZ() < 0 || canonical.getZ() >= 48) continue;
			BlockPos pos = rotate(canonical, rotation);
			fitted.add(new StructureTemplate.StructureBlockInfo(pos, block.state().rotate(rotation), block.nbt()));
		}
		if (fitted.isEmpty()) throw new IllegalArgumentException("Empty extra-small floor");
		return NetherMegaSupports.encode(fitted, 1);
	}
	private static void validatePorts(StructureTemplate source, List<StructureTemplate.StructureBlockInfo> blocks, int degree, boolean straight) {
		Set<BlockPos> occupied = new HashSet<>(); for (var block : blocks) occupied.add(block.pos());
		int sx = source.getSize().getX(), sz = source.getSize().getZ();
		if (straight && sx != 2) throw new IllegalArgumentException("Straight extra-small prototypes must be two blocks wide");
		if (!straight && degree == 2 && (sx != 27 || sz != 27)) throw new IllegalArgumentException("Corner extra-small prototype must be 27x27");
		if (degree >= 3 && sx != 48) throw new IllegalArgumentException("Junction extra-small prototypes must span the 48-block cell");
	}
	static BlockPos rotate(BlockPos p, Rotation rotation) {
		return NetherMegaStructure.rotateCellOrigin(p, rotation);
	}
}
