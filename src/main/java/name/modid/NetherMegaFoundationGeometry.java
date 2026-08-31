package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;

/** Per-start foundation additions and weathering, kept outside the shared cache. */
final class NetherMegaFoundationGeometry {
	static StructureTemplate template(StructureTemplate base, StructureTemplate pillar, NetherMegaAssembly.Spec assembly, int floorY) {
		if (assembly.rooms() == 0 && !assembly.architecture().ruined()) return base;
		Map<BlockPos, StructureBlockInfo> blocks = new LinkedHashMap<>();
		for (var b : NetherMegaSupports.solidBlocks(base)) blocks.put(b.pos(), b);
		int top = pillar.getSize().getY() - 1, bottom = floorY - 1 - top;
		for (var station : NetherMegaRooms.supportStations(assembly.architecture(), assembly.rooms(), pillar.getSize().getX(), pillar.getSize().getZ()))
			for (var b : NetherMegaSupports.solidBlocks(pillar)) {
				BlockPos p = StructureTemplate.transform(b.pos(), Mirror.NONE, station.rotation(), BlockPos.ZERO).offset(station.origin()).offset(0, bottom, 0);
				var state = b.state().rotate(station.rotation());
				if (p.getY() >= 0) blocks.put(p, new StructureBlockInfo(p, state, b.nbt()));
				if (b.pos().getY() == 0) for (int y = 0; y < bottom; y++) blocks.put(p.atY(y), new StructureBlockInfo(p.atY(y), state, null));
			}
		return NetherMegaRuins.foundation(NetherMegaSupports.encode(List.copyOf(blocks.values()), floorY), assembly.architecture(), floorY);
	}
	static Set<BlockPos> roomContacts(NetherMegaAssembly.Spec assembly) {
		String family = assembly.architecture().foundation();
		int width = family.contains("pillars_3/") ? 5 : 6, depth = family.contains("pillars_7/") ? 12 : width;
		Set<BlockPos> result = new HashSet<>();
		if (family.isEmpty()) return result;
		for (var station : NetherMegaRooms.supportStations(assembly.architecture(), assembly.rooms(), width, depth))
			for (int x = 0; x < width; x++) for (int z = 0; z < depth; z++)
				result.add(StructureTemplate.transform(new BlockPos(x, 0, z), Mirror.NONE, station.rotation(), BlockPos.ZERO).offset(station.origin()));
		return result;
	}
}
