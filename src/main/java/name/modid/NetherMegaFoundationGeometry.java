package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;

/** Per-start foundation additions and weathering, kept outside the shared cache. */
final class NetherMegaFoundationGeometry {
	static final net.minecraft.resources.ResourceLocation SMALL = NetherMegaPlanner.base("solid_small");
	static StructureTemplate template(StructureTemplate base, StructureTemplate pillar, NetherMegaAssembly.Spec assembly, int floorY) {
		return template(base,pillar,assembly,floorY,null);
	}
	static StructureTemplate template(StructureTemplate base, StructureTemplate pillar, NetherMegaAssembly.Spec assembly, int floorY, StructureTemplate small) {
		if (assembly.rooms() == 0 && !assembly.architecture().ruined()) return base;
		Map<BlockPos, StructureBlockInfo> blocks = new LinkedHashMap<>();
		for (var b : NetherMegaSupports.solidBlocks(base)) blocks.put(b.pos(), b);
		int top = pillar.getSize().getY() - 1, bottom = floorY - 1 - top;
		for (var station : NetherMegaRooms.supportStations(assembly.architecture(), assembly.rooms() & ~assembly.solidRooms(), pillar.getSize().getX(), pillar.getSize().getZ()))
			for (var b : NetherMegaSupports.solidBlocks(pillar)) {
				BlockPos p = StructureTemplate.transform(b.pos(), Mirror.NONE, station.rotation(), BlockPos.ZERO).offset(station.origin()).offset(0, bottom, 0);
				var state = b.state().rotate(station.rotation());
				if (p.getY() >= 0) blocks.put(p, new StructureBlockInfo(p, state, b.nbt()));
				if (b.pos().getY() == 0) for (int y = 0; y < bottom; y++) blocks.put(p.atY(y), new StructureBlockInfo(p.atY(y), state, null));
			}
		if (assembly.solidRooms()!=0) {
			if (small==null || small.getSize().getX()!=17 || small.getSize().getY()!=47 || small.getSize().getZ()!=17)
				throw new IllegalArgumentException("Room solid_small requires the 17x47x17 template");
			int bottomY=floorY-small.getSize().getY();
			for (var station : NetherMegaRooms.supportStations(assembly.architecture(),assembly.solidRooms(),17,17))
				for (var b : NetherMegaSupports.solidBlocks(small)) {
					BlockPos p=StructureTemplate.transform(b.pos(),Mirror.NONE,station.rotation(),BlockPos.ZERO).offset(station.origin()).offset(0,bottomY,0);
					var state=b.state().rotate(station.rotation());
					if (p.getY()>=0) blocks.put(p,new StructureBlockInfo(p,state,b.nbt()));
					if (b.pos().getY()==0) for (int y=0;y<bottomY;y++) blocks.put(p.atY(y),new StructureBlockInfo(p.atY(y),state,null));
				}
		}
		return NetherMegaRuins.foundation(NetherMegaSupports.encode(List.copyOf(blocks.values()), floorY), assembly.architecture(), floorY);
	}
	static Set<BlockPos> roomContacts(NetherMegaAssembly.Spec assembly) {
		String family = assembly.architecture().foundation();
		int width = family.contains("pillars_3/") ? 5 : 6, depth = family.contains("pillars_7/") ? 12 : width;
		Set<BlockPos> result = new HashSet<>();
		for (var station : NetherMegaRooms.supportStations(assembly.architecture(), assembly.solidRooms(),17,17))
			for (int x=0;x<17;x++) for(int z=0;z<17;z++) result.add(StructureTemplate.transform(new BlockPos(x,0,z),Mirror.NONE,station.rotation(),BlockPos.ZERO).offset(station.origin()));
		if (family.isEmpty()) return result;
		for (var station : NetherMegaRooms.supportStations(assembly.architecture(), assembly.rooms() & ~assembly.solidRooms(), width, depth))
			for (int x = 0; x < width; x++) for (int z = 0; z < depth; z++)
				result.add(StructureTemplate.transform(new BlockPos(x, 0, z), Mirror.NONE, station.rotation(), BlockPos.ZERO).offset(station.origin()));
		return result;
	}
}
