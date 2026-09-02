package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;

/** Registered source designs and receiving slots in the authored closed_1 bridge.
 * Air is part of a design. The ninth design is masonry, not an empty wall hole. */
final class NetherMegaWindows {
	static final net.minecraft.resources.ResourceLocation SOURCE = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID, "nether_megastructure/architecture/bridge_small/closed_1");
	record Design(String id, int sourceZ) {}
	record Slot(String id, int x, int z) {}
	static final List<Design> DESIGNS;
	static final List<Slot> SLOTS;
	static {
		List<Design> designs = new ArrayList<>();
		for (int i = 0; i < 8; i++) designs.add(new Design("window_" + (i + 1), i * 6));
		designs.add(new Design("window_none", -1)); DESIGNS = List.copyOf(designs);
		List<Slot> slots = new ArrayList<>();
		for (int side : new int[]{0, 7}) for (int bay = 0; bay < 8; bay++) slots.add(new Slot((side == 0 ? "west_" : "east_") + (bay + 1), side, bay * 6));
		SLOTS = List.copyOf(slots);
	}
	static void apply(Map<BlockPos, StructureBlockInfo> blocks, int variant) {
		Design design = DESIGNS.get(variant);
		Map<BlockPos, StructureBlockInfo> original = Map.copyOf(blocks);
		for (Slot slot : SLOTS) for (int y = 2; y <= 7; y++) for (int z = 0; z < 6; z++) {
			BlockPos pos = new BlockPos(slot.x, y, slot.z + z);
			var source = design.sourceZ < 0 ? null : original.get(new BlockPos(slot.x, y, design.sourceZ + z));
			var state = design.sourceZ < 0 ? Blocks.NETHER_BRICKS.defaultBlockState() : source == null ? Blocks.AIR.defaultBlockState() : source.state();
			blocks.put(pos, new StructureBlockInfo(pos, state, source == null ? null : source.nbt()));
		}
	}

	/** A full six-block-wide bay on fitted geometry, before the cell rotation.
	 * sourceX selects the correct authored wall face; rotation also turns stairs/fences. */
	record FacadeSlot(String id, BlockPos origin, Rotation rotation, int sourceX) {
		BlockPos position(int along, int y) {
			return origin.offset(StructureTemplate.transform(new BlockPos(0, y, along),
				net.minecraft.world.level.block.Mirror.NONE, rotation, BlockPos.ZERO));
		}
	}
	static List<FacadeSlot> slots(String module) {
		List<FacadeSlot> result = new ArrayList<>();
		switch (module) {
			case "room" -> {
				for (int start : new int[]{3, 10}) {
					result.add(new FacadeSlot("room_w" + start, new BlockPos(0, 0, start), Rotation.NONE, 0));
					result.add(new FacadeSlot("room_e" + start, new BlockPos(18, 0, start), Rotation.NONE, 7));
					result.add(new FacadeSlot("room_n" + start, new BlockPos(start + 5, 0, 0), Rotation.CLOCKWISE_90, 0));
					result.add(new FacadeSlot("room_s" + start, new BlockPos(start + 5, 0, 18), Rotation.CLOCKWISE_90, 7));
				}
			}
			case "bridge_small" -> { vertical(result, 20, 0, 47, 0); vertical(result, 27, 0, 47, 7); }
			case "stairs_small" -> { vertical(result, 20, 0, 47, 0); vertical(result, 27, 0, 47, 7); }
			case "corner_small" -> {
				vertical(result, 20, 0, 20, 0); vertical(result, 27, 0, 27, 7);
				horizontal(result, 20, 0, 20, 0); horizontal(result, 27, 0, 27, 7);
			}
			case "crossroads_small" -> {
				for (int x : new int[]{20, 27}) { vertical(result, x, 0, 20, x == 20 ? 0 : 7); vertical(result, x, 27, 47, x == 20 ? 0 : 7); }
				for (int z : new int[]{20, 27}) { horizontal(result, z, 0, 20, z == 20 ? 0 : 7); horizontal(result, z, 27, 47, z == 20 ? 0 : 7); }
			}
			case "three_way_crossroads_small" -> {
				vertical(result, 20, 0, 20, 0); vertical(result, 27, 0, 20, 7);
				horizontal(result, 20, 0, 20, 0); horizontal(result, 20, 27, 47, 0); horizontal(result, 27, 0, 47, 7);
			}
			case "dead_end_small" -> {
				vertical(result, 20, 0, 23, 0); vertical(result, 27, 0, 23, 7);
			}
			default -> throw new IllegalArgumentException("Unregistered closed_1 facade: " + module);
		}
		return List.copyOf(result);
	}
	private static void vertical(List<FacadeSlot> slots, int x, int from, int to, int sourceX) {
		for (int z = Math.floorDiv(from + 5, 6) * 6; z + 5 <= to; z += 6)
			slots.add(new FacadeSlot("x" + x + "_z" + z, new BlockPos(x, 0, z), Rotation.NONE, sourceX));
	}
	private static void horizontal(List<FacadeSlot> slots, int z, int from, int to, int sourceX) {
		for (int x = Math.floorDiv(from + 5, 6) * 6; x + 5 <= to; x += 6)
			slots.add(new FacadeSlot("z" + z + "_x" + x, new BlockPos(x + 5, 0, z), Rotation.CLOCKWISE_90, sourceX));
	}
	static void applyToModule(Map<BlockPos, StructureBlockInfo> fitted, String module, int variant, StructureTemplate designSource) {
		if (designSource.getSize().getX() != 8 || designSource.getSize().getY() != 11 || designSource.getSize().getZ() != 48)
			throw new IllegalArgumentException("Window designs must come from bridge_small/closed_1");
		Map<BlockPos, StructureBlockInfo> designs = new HashMap<>();
		for (var b : NetherMegaSupports.blocks(designSource, true)) designs.put(b.pos(), b);
		Design design = DESIGNS.get(variant);
		for (FacadeSlot slot : slots(module)) for (int y = 2; y <= 7; y++) for (int along = 0; along < 6; along++) {
			BlockPos flat = slot.position(along,y);
			BlockPos pos = module.equals("stairs_small") ? flat.above(stairRise(flat.getZ())) : flat;
			var source = design.sourceZ < 0 ? null : designs.get(new BlockPos(slot.sourceX, y, design.sourceZ + along));
			var state = design.sourceZ < 0 ? Blocks.NETHER_BRICKS.defaultBlockState() : source == null ? Blocks.AIR.defaultBlockState() : source.state();
			fitted.put(pos, new StructureBlockInfo(pos, state.rotate(slot.rotation), source == null ? null : source.nbt()));
		}
	}
	/** Exact rise of the authored stairs_small walking profile, including its
	 * two seven-block landings. Windows follow the wall instead of staying at Y=2. */
	static int stairRise(int z) {
		if(z<=8) return (z+1)/2;
		if(z<=14) return 4;
		if(z<=22) return 4+(z-13)/2;
		if(z<=29) return 8;
		if(z<=36) return 8+(z-28)/2;
		return 12;
	}
}
