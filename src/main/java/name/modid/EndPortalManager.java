package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class EndPortalManager {
	private static final ThreadLocal<Boolean> MUTATING_PORTAL = ThreadLocal.withInitial(() -> false);

	private EndPortalManager() {
	}

	public static void onBlockChanged(ServerLevel level, BlockPos position, BlockState oldState, BlockState newState) {
		if (MUTATING_PORTAL.get() || (!isPortalPart(oldState) && !isPortalPart(newState))) {
			return;
		}

		closeBrokenPortalNear(level, position, oldState, newState);
	}

	private static void closeBrokenPortalNear(ServerLevel level, BlockPos changedPosition, BlockState oldState, BlockState newState) {
		boolean frameChanged = oldState.is(Blocks.END_PORTAL_FRAME) || newState.is(Blocks.END_PORTAL_FRAME);
		boolean portalChanged = oldState.is(Blocks.END_PORTAL) || newState.is(Blocks.END_PORTAL);

		forEachPossibleCenter(changedPosition, center -> {
			boolean completePortalNearChangedFrame = frameChanged
				&& isFramePosition(center, changedPosition)
				&& hasCompletePortalInterior(level, center);
			boolean changedPortalBelongsToInterior = portalChanged
				&& isInteriorPosition(center, changedPosition)
				&& hasAllOtherPortalBlocks(level, center, changedPosition);

			if ((completePortalNearChangedFrame || changedPortalBelongsToInterior)
				&& (!hasCompleteFrame(level, center) || !hasCompletePortalInterior(level, center))) {
				clearPortal(level, center);
			}
		});
	}

	private static boolean hasCompleteFrame(ServerLevel level, BlockPos center) {
		for (int offset = -1; offset <= 1; offset++) {
			if (!isEyeFrame(level, center.offset(offset, 0, -2), Direction.SOUTH)
				|| !isEyeFrame(level, center.offset(offset, 0, 2), Direction.NORTH)
				|| !isEyeFrame(level, center.offset(-2, 0, offset), Direction.EAST)
				|| !isEyeFrame(level, center.offset(2, 0, offset), Direction.WEST)) {
				return false;
			}
		}
		return true;
	}

	private static boolean isEyeFrame(ServerLevel level, BlockPos position, Direction facing) {
		BlockState state = level.getBlockState(position);
		return state.is(Blocks.END_PORTAL_FRAME)
			&& state.getValue(EndPortalFrameBlock.HAS_EYE)
			&& state.getValue(EndPortalFrameBlock.FACING) == facing;
	}

	private static boolean hasCompletePortalInterior(ServerLevel level, BlockPos center) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				if (!level.getBlockState(center.offset(x, 0, z)).is(Blocks.END_PORTAL)) {
					return false;
				}
			}
		}
		return true;
	}

	private static boolean hasAllOtherPortalBlocks(ServerLevel level, BlockPos center, BlockPos changedPosition) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				BlockPos interiorPosition = center.offset(x, 0, z);
				if (!interiorPosition.equals(changedPosition)
					&& !level.getBlockState(interiorPosition).is(Blocks.END_PORTAL)) {
					return false;
				}
			}
		}
		return true;
	}

	private static void clearPortal(ServerLevel level, BlockPos center) {
		runPortalMutation(() -> {
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					BlockPos interiorPosition = center.offset(x, 0, z);
					if (level.getBlockState(interiorPosition).is(Blocks.END_PORTAL)) {
						level.removeBlock(interiorPosition, false);
					}
				}
			}
		});
	}

	private static void runPortalMutation(Runnable mutation) {
		boolean wasMutating = MUTATING_PORTAL.get();
		MUTATING_PORTAL.set(true);
		try {
			mutation.run();
		} finally {
			MUTATING_PORTAL.set(wasMutating);
		}
	}

	private static boolean isFramePosition(BlockPos center, BlockPos position) {
		int x = position.getX() - center.getX();
		int z = position.getZ() - center.getZ();
		return position.getY() == center.getY()
			&& ((Math.abs(x) == 2 && Math.abs(z) <= 1) || (Math.abs(z) == 2 && Math.abs(x) <= 1));
	}

	private static boolean isInteriorPosition(BlockPos center, BlockPos position) {
		return position.getY() == center.getY()
			&& Math.abs(position.getX() - center.getX()) <= 1
			&& Math.abs(position.getZ() - center.getZ()) <= 1;
	}

	private static boolean isPortalPart(BlockState state) {
		return state.is(Blocks.END_PORTAL_FRAME) || state.is(Blocks.END_PORTAL);
	}

	private static void forEachPossibleCenter(BlockPos position, java.util.function.Consumer<BlockPos> consumer) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				consumer.accept(position.offset(x, 0, z));
			}
		}
	}
}
