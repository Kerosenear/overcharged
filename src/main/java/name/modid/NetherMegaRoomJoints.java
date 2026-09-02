package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;

/** Six authored-style junction recipes. Coordinates come from each specific
 * room slot, including the off-centre dead end and the corner's terminal arm. */
final class NetherMegaRoomJoints {
	static void prepare(Map<BlockPos, StructureBlockInfo> blocks, NetherMegaRooms.Slot slot, String style, Rotation rotation) {
		Set<BlockPos> opening = new HashSet<>();
		for (int lane = -1; lane <= 6; lane++) for (int depth = -2; depth <= 2; depth++) for (int y = 2; y <= 12; y++)
			opening.add(pos(slot, rotation, lane, y, depth));
		clearDecorations(blocks,style,opening);
		for (int lane = 0; lane < 6; lane++) for (int depth = -2; depth <= 2; depth++) {
			put(blocks, pos(slot, rotation, lane, 0, depth), Blocks.NETHER_BRICKS.defaultBlockState());
			put(blocks, pos(slot, rotation, lane, 1, depth), Blocks.NETHER_BRICKS.defaultBlockState());
		}
	}
	static void clearDecorations(Map<BlockPos,StructureBlockInfo> blocks,String style,Set<BlockPos> opening) {
		if (style.equals("alley")) NetherMegaTrees.clearIntersecting(blocks, opening::contains);
		if (style.equals("open_1")) {
			// Tall finials/arches are complete ornaments above the rail: do not
			// saw one in half simply because its last stair enters the doorway.
			Set<BlockPos> unseen = new HashSet<>();
			for (var b : blocks.values()) if (b.pos().getY() >= 3 && !b.state().isAir()) unseen.add(b.pos());
			while (!unseen.isEmpty()) {
				Set<BlockPos> group = new HashSet<>(); ArrayDeque<BlockPos> q = new ArrayDeque<>(); q.add(unseen.iterator().next());
				while (!q.isEmpty()) { BlockPos p = q.remove(); if (!unseen.remove(p)) continue;
					group.add(p); for (Direction d : Direction.values()) if (unseen.contains(p.relative(d))) q.add(p.relative(d)); }
				if (group.stream().anyMatch(opening::contains)) group.forEach(blocks::remove);
			}
		}
	}
	static void finish(Map<BlockPos, StructureBlockInfo> blocks, NetherMegaRooms.Slot slot, String style, Rotation rotation) {
		Direction along = direction(slot, rotation, true);
		switch (style) {
			case "open_1" -> {
				for (int lane : new int[]{-1, 6}) {
					put(blocks, pos(slot, rotation, lane, 2, 0), Blocks.NETHER_BRICKS.defaultBlockState());
					put(blocks, pos(slot, rotation, lane, 3, 0), stair(lane < 0 ? along.getOpposite() : along, Half.BOTTOM, StairsShape.STRAIGHT));
				}
			}
			case "open_2" -> {
				for (int lane : new int[]{-1, 6}) put(blocks, pos(slot, rotation, lane, 2, 0), Blocks.NETHER_BRICK_SLAB.defaultBlockState());
			}
			case "alley" -> {
				Direction normal = direction(slot, rotation, false);
				for (int lane = 2; lane <= 3; lane++) for (int depth = -2; depth <= 4; depth++)
					put(blocks, pos(slot, rotation, lane, 1, depth), Blocks.STRIPPED_CRIMSON_STEM.defaultBlockState().setValue(RotatedPillarBlock.AXIS, normal.getAxis()));
				for (int lane : new int[]{-1, 6}) put(blocks, pos(slot, rotation, lane, 2, 0), Blocks.NETHER_BRICK_WALL.defaultBlockState());
			}
			case "ribcage" -> {
				// Continue the module's two-wide spine into the recessed room roof;
				// keep the flanking bays open rather than building an eight-wide box.
				for (int lane = 2; lane <= 3; lane++) for (int depth = -4; depth <= 4; depth++) {
					put(blocks, pos(slot, rotation, lane, 6, depth), Blocks.NETHER_BRICKS.defaultBlockState());
					put(blocks, pos(slot, rotation, lane, 7, depth), Blocks.NETHER_BRICK_SLAB.defaultBlockState());
				}
				for (int lane : new int[]{-1, 6}) for (int y = 2; y <= 4; y++) put(blocks, pos(slot, rotation, lane, y, 0), Blocks.NETHER_BRICKS.defaultBlockState());
				for (int lane = 0; lane < 6; lane++) put(blocks, pos(slot, rotation, lane, 6, 0), Blocks.NETHER_BRICKS.defaultBlockState());
				for (int lane : new int[]{0, 5}) put(blocks, pos(slot, rotation, lane, 5, 0), stair(lane == 0 ? along.getOpposite() : along, Half.TOP, StairsShape.STRAIGHT));
			}
			case "closed_1", "closed_2" -> {
				int roof = style.equals("closed_1") ? 10 : 7;
				for (int lane : new int[]{-1, 6}) for (int y = 2; y < roof; y++) put(blocks, pos(slot, rotation, lane, y, 0), Blocks.NETHER_BRICKS.defaultBlockState());
				for (int lane = -1; lane <= 6; lane++) for (int depth = -3; depth <= 3; depth++) {
					put(blocks, pos(slot, rotation, lane, roof, depth), Blocks.NETHER_BRICKS.defaultBlockState());
					if (lane >= 0 && lane < 6) put(blocks, pos(slot, rotation, lane, roof + 1, depth),
						(style.equals("closed_1") ? Blocks.NETHER_BRICKS : Blocks.NETHER_BRICK_SLAB).defaultBlockState());
				}
				if (style.equals("closed_2")) cornice(blocks, slot, rotation);
			}
			default -> throw new IllegalArgumentException("Unregistered room joint style " + style);
		}
	}
	private static void cornice(Map<BlockPos, StructureBlockInfo> blocks, NetherMegaRooms.Slot slot, Rotation rotation) {
		for (int lane = -2; lane <= 7; lane++) for (int depth = -3; depth <= 3; depth++) {
			BlockPos p = pos(slot, rotation, lane, 6, depth);
			if (!solid(blocks, p.above()) || solid(blocks, p.below())) continue;
			List<Direction> walls = new ArrayList<>();
			for (Direction d : NetherMegaPlanner.SIDES) if (solid(blocks, p.below().relative(d))) walls.add(d);
			if (walls.isEmpty()) {
				var old = blocks.get(p);
				if (old != null && old.state().is(Blocks.NETHER_BRICK_STAIRS)) put(blocks, p, Blocks.AIR.defaultBlockState());
				continue;
			}
			Direction facing = walls.get(0); StairsShape shape = walls.contains(facing.getClockWise()) ? StairsShape.INNER_RIGHT
				: walls.contains(facing.getCounterClockWise()) ? StairsShape.INNER_LEFT : StairsShape.STRAIGHT;
			put(blocks, p, stair(facing, Half.TOP, shape));
		}
	}
	private static boolean solid(Map<BlockPos, StructureBlockInfo> blocks, BlockPos p) {
		var b = blocks.get(p); return b != null && (b.state().is(Blocks.NETHER_BRICKS) || b.state().is(Blocks.CRACKED_NETHER_BRICKS));
	}
	private static BlockState stair(Direction facing, Half half, StairsShape shape) {
		return Blocks.NETHER_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half).setValue(StairBlock.SHAPE, shape);
	}
	private static Direction direction(NetherMegaRooms.Slot slot, Rotation rotation, boolean along) {
		BlockPos a = pos(slot, rotation, 0, 0, 0), b = pos(slot, rotation, along ? 1 : 0, 0, along ? 0 : 1);
		return Direction.fromDelta(b.getX() - a.getX(), 0, b.getZ() - a.getZ());
	}
	private static BlockPos pos(NetherMegaRooms.Slot slot, Rotation rotation, int lane, int y, int depth) {
		return NetherMegaStructure.rotateCellOrigin(slot.door(lane, y, depth), rotation);
	}
	private static void put(Map<BlockPos, StructureBlockInfo> blocks, BlockPos p, BlockState state) {
		if (p.getX() < 0 || p.getX() >= 48 || p.getZ() < 0 || p.getZ() >= 48) throw new IllegalArgumentException("Room joint escaped owning cell");
		blocks.put(p, new StructureBlockInfo(p, state, null));
	}
}
