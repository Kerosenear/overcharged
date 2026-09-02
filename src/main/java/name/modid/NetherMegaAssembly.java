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
	record Spec(NetherMegaArchitecture.Spec architecture, int rooms, List<NetherMegaDecor.Placement> decor, int towerRooms, int roomVariants, int solidRooms) {
		Spec(NetherMegaArchitecture.Spec architecture, int rooms, List<NetherMegaDecor.Placement> decor) { this(architecture, rooms, decor, 0); }
		Spec(NetherMegaArchitecture.Spec architecture, int rooms, List<NetherMegaDecor.Placement> decor, int towerRooms) { this(architecture,rooms,decor,towerRooms,0,0); }
		Spec { decor = List.copyOf(decor); if ((towerRooms & ~rooms) != 0 || Integer.bitCount(towerRooms) > 1) throw new IllegalArgumentException("Tower must own one existing room");
			if (!NetherMegaCrystalTowers.eligible(architecture)) towerRooms = 0;
			for (int i=0;i<4;i++) if ((roomVariants >> (i*2) & 3)!=0) {
				if ((roomVariants >> (i*2) & 3)==3 || (rooms & 1<<i)==0) throw new IllegalArgumentException("Invalid room tower variant");
				solidRooms |= 1<<i; towerRooms &= ~(1<<i);
			}
			solidRooms &= rooms;
		}
		int roomVariant(int index) { return roomVariants >> (index*2) & 3; }
		Spec withTowerRooms(int selected) { return new Spec(architecture, rooms, decor, selected,roomVariants,solidRooms); }
		CompoundTag save() {
			CompoundTag tag = new CompoundTag(); tag.putInt("Version", 3); tag.put("Architecture", architecture.save()); tag.putInt("Rooms", rooms); tag.putInt("TowerRooms", towerRooms);
			tag.putInt("RoomVariants",roomVariants); tag.putInt("SolidRooms",solidRooms);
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
			return new Spec(NetherMegaArchitecture.Spec.load(tag.getCompound("Architecture")), tag.getInt("Rooms"), decor, tag.getInt("TowerRooms"),tag.getInt("RoomVariants"),tag.getInt("SolidRooms"));
		}
	}
	static Spec spec(NetherMegaArchitecture.Spec architecture, NetherMegaRooms.Settings rooms, List<NetherMegaDecor.Placement> decor) {
		return spec(architecture,rooms,decor,46);
	}
	static Spec spec(NetherMegaArchitecture.Spec architecture, NetherMegaRooms.Settings rooms, List<NetherMegaDecor.Placement> decor, int floorY) {
		int selected=NetherMegaRooms.select(architecture,rooms), variants=0, solids=0;
		for (int i=0;i<4;i++) if ((selected & 1<<i)!=0) {
			int variant=NetherMegaRooms.towerVariant(architecture,i,rooms,floorY); variants |= variant << (i*2);
			if (variant!=0 || NetherMegaRooms.solidSmall(architecture,i,rooms)) solids |= 1<<i;
		}
		return new Spec(architecture, selected, decor.stream().filter(p -> NetherMegaDecor.erodes(p.template())).toList(),0,variants,solids);
	}
	static StructureTemplate template(Function<ResourceLocation, StructureTemplate> loader, Spec spec) {
		var a = spec.architecture(); boolean narrow = a.module().endsWith("_extra_small");
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/layout/" + a.module());
		StructureTemplate floor = loader.apply(id);
		if (narrow) floor = NetherMegaNarrowLayouts.template(floor, a.mask());
		Rotation rotation = narrow ? Rotation.NONE : NetherMegaStructure.rotationForMask(a.mask(),a.stairLow());
		BlockPos origin = narrow ? BlockPos.ZERO : NetherMegaStructure.placementFor(id, rotation, 0, 0, 0);
		Map<BlockPos, StructureBlockInfo> blocks = new LinkedHashMap<>();
		for (var b : NetherMegaSupports.blocks(floor, true)) {
			BlockPos p = StructureTemplate.transform(b.pos(), Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
			blocks.put(p, new StructureBlockInfo(p, b.state().rotate(rotation), b.nbt()));
		}
		StructureTemplate architecture = loader.apply(a.template());
		Set<BlockPos> layoutFootprint=new HashSet<>();
		for(var b:blocks.values()) if(b.state().is(net.minecraft.world.level.block.Blocks.NETHER_BRICKS) || b.state().is(net.minecraft.world.level.block.Blocks.CRACKED_NETHER_BRICKS)) layoutFootprint.add(b.pos());
		if (architecture.getSize().getX() > 0) {
			architecture = NetherMegaArchitectureGeometry.template(architecture, a,
				a.variant().equals("closed_1") ? loader.apply(NetherMegaWindows.SOURCE) : architecture);
			for (var b : NetherMegaSupports.blocks(architecture, true)) {
				BlockPos p = b.pos().offset(0, narrow ? 0 : 1, 0);
				blocks.put(p, new StructureBlockInfo(p, b.state(), b.nbt()));
			}
			if (!narrow) {
				NetherMegaRooms.apply(blocks, a, spec.rooms(), spec.towerRooms(), spec.roomVariants(), loader);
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
		if (spec.towerRooms() != 0) NetherMegaCrystalTowers.apply(blocks, spec, loader.apply(NetherMegaCrystalTowers.TEMPLATE));
		AncientMud.floor(blocks,layoutFootprint,a.biome());
		int height = blocks.keySet().stream().mapToInt(BlockPos::getY).max().orElse(0) + 1;
		StructureTemplate result = NetherMegaSupports.encode(List.copyOf(blocks.values()), height);
		return NetherMegaRuins.template(result, a, NetherMegaRuins.Layer.ASSEMBLY, NetherMegaFoundationGeometry.roomContacts(spec));
	}
}
