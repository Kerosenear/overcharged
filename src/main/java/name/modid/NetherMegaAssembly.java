package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;
import java.util.function.Function;

/** Fresh modules are composed before erosion. Old separate-layer pieces still
 * load through their original path; no authored NBT or existing world is edited. */
final class NetherMegaAssembly {
	private NetherMegaAssembly() {}
	record Spec(NetherMegaArchitecture.Spec architecture, int rooms, List<NetherMegaDecor.Placement> decor) {
		Spec { decor = List.copyOf(decor); }
		CompoundTag save() {
			CompoundTag tag = new CompoundTag(); tag.putInt("Version", 1); tag.put("Architecture", architecture.save()); tag.putInt("Rooms", rooms);
			ListTag entries = new ListTag();
			for (var p : decor) {
				CompoundTag item = new CompoundTag(); item.putString("Template", p.template().toString());
				item.putInt("X", p.localOrigin().getX()); item.putInt("Y", p.localOrigin().getY()); item.putInt("Z", p.localOrigin().getZ());
				item.putInt("Rotation", p.rotation().ordinal()); if (p.variant() != null) item.put("Variant", p.variant().save()); entries.add(item);
			}
			tag.put("Decor", entries); return tag;
		}
		static Spec load(CompoundTag tag) {
			List<NetherMegaDecor.Placement> decor = new ArrayList<>(); ListTag list = tag.getList("Decor", 10);
			for (int i = 0; i < list.size(); i++) {
				CompoundTag p = list.getCompound(i);
				decor.add(new NetherMegaDecor.Placement(ResourceLocation.parse(p.getString("Template")),
					new BlockPos(p.getInt("X"), p.getInt("Y"), p.getInt("Z")), Rotation.values()[Math.floorMod(p.getInt("Rotation"), 4)],
					p.contains("Variant") ? NetherMegaDecor.Variant.load(p.getCompound("Variant")) : null));
			}
			return new Spec(NetherMegaArchitecture.Spec.load(tag.getCompound("Architecture")), tag.getInt("Rooms"), decor);
		}
	}
	static Spec spec(NetherMegaArchitecture.Spec architecture, NetherMegaRooms.Settings rooms, List<NetherMegaDecor.Placement> decor) {
		return new Spec(architecture, NetherMegaRooms.select(architecture, rooms), decor.stream().filter(p -> NetherMegaDecor.erodes(p.template())).toList());
	}
	static StructureTemplate template(Function<ResourceLocation, StructureTemplate> loader, Spec spec) {
		var a = spec.architecture(); boolean narrow = a.module().endsWith("_extra_small");
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/layout/" + a.module());
		StructureTemplate floor = loader.apply(id);
		if (narrow) floor = NetherMegaNarrowLayouts.template(floor, a.mask());
		Rotation rotation = narrow ? Rotation.NONE : NetherMegaStructure.rotationForMask(a.mask(), null);
		BlockPos origin = narrow ? BlockPos.ZERO : NetherMegaStructure.placementFor(id, rotation, 0, 0, 0);
		Map<BlockPos, StructureBlockInfo> blocks = new LinkedHashMap<>();
		for (var b : NetherMegaSupports.blocks(floor, true)) {
			BlockPos p = StructureTemplate.transform(b.pos(), Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
			blocks.put(p, new StructureBlockInfo(p, b.state().rotate(rotation), b.nbt()));
		}
		StructureTemplate architecture = loader.apply(a.template());
		if (architecture.getSize().getX() > 0) {
			architecture = NetherMegaArchitectureGeometry.template(architecture, a,
				a.variant().equals("closed_1") ? loader.apply(NetherMegaWindows.SOURCE) : architecture);
			for (var b : NetherMegaSupports.blocks(architecture, true)) {
				BlockPos p = b.pos().offset(0, narrow ? 0 : 1, 0);
				blocks.put(p, new StructureBlockInfo(p, b.state(), b.nbt()));
			}
			if (!narrow) {
				NetherMegaRooms.apply(blocks, a, spec.rooms(), loader);
				for (var placement : spec.decor()) {
					StructureTemplate decor = loader.apply(placement.template()); if (decor.getSize().getX() == 0) continue;
					if (placement.variant() != null) decor = NetherMegaDecorGeometry.template(decor, placement.variant());
					for (var b : NetherMegaSupports.blocks(decor, true)) {
						BlockPos p = StructureTemplate.transform(b.pos(), Mirror.NONE, placement.rotation(), BlockPos.ZERO)
							.offset(placement.localOrigin()).above();
						blocks.put(p, new StructureBlockInfo(p, b.state().rotate(placement.rotation()), b.nbt()));
					}
				}
			}
		}
		int height = blocks.keySet().stream().mapToInt(BlockPos::getY).max().orElse(0) + 1;
		StructureTemplate result = NetherMegaSupports.encode(List.copyOf(blocks.values()), height);
		return NetherMegaRuins.template(result, a, NetherMegaRuins.Layer.ASSEMBLY, NetherMegaFoundationGeometry.roomContacts(spec));
	}
}
