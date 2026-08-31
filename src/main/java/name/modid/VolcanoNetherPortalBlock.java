package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class VolcanoNetherPortalBlock extends Block implements Portal {
	private static final int SAFE_DESTINATION_SEARCH_RADIUS = 6;

	public VolcanoNetherPortalBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos position, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos position, Entity entity) {
		if (!level.isClientSide) {
			if (level instanceof ServerLevel serverLevel) {
				HomePortalLinks.registerVolcanoPortal(serverLevel, position);
			}
			entity.setAsInsidePortal(this, position);
		}
	}

	@Override
	public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos position) {
		if (level.dimension() == Level.NETHER) {
			return null;
		}

		ServerLevel nether = level.getServer().getLevel(Level.NETHER);
		if (nether == null) {
			return null;
		}
		BlockPos linkedHome = HomePortalLinks.getHomeDestination(level, position);
		if (linkedHome != null) {
			return new DimensionTransition(
				nether,
				Vec3.atBottomCenterOf(linkedHome),
				Vec3.ZERO,
				entity.getYRot(),
				entity.getXRot(),
				DimensionTransition.PLAY_PORTAL_SOUND
			);
		}
		if (entity instanceof ServerPlayer player) {
			((NetherPortalOriginHolder) player).overcharged$setNetherPortalOrigin(level.dimension(), position);
		}

		BlockPos destination = findSafeDestination(nether, position);
		return new DimensionTransition(
			nether,
			Vec3.atBottomCenterOf(destination),
			Vec3.ZERO,
			entity.getYRot(),
			entity.getXRot(),
			DimensionTransition.PLAY_PORTAL_SOUND
		);
	}

	@Override
	protected void neighborChanged(
		BlockState state,
		Level level,
		BlockPos position,
		Block changedBlock,
		BlockPos changedPosition,
		boolean movedByPiston
	) {
		super.neighborChanged(state, level, position, changedBlock, changedPosition, movedByPiston);
		if (!level.isClientSide && !hasPortalSupport(level, position)) {
			level.removeBlock(position, false);
		}
	}

	private static BlockPos findSafeDestination(ServerLevel level, BlockPos source) {
		int centerX = Math.floorDiv(source.getX(), 8);
		int centerZ = Math.floorDiv(source.getZ(), 8);
		for (int radius = 0; radius <= SAFE_DESTINATION_SEARCH_RADIUS; radius++) {
			for (int offsetX = -radius; offsetX <= radius; offsetX++) {
				for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
					if (Math.max(Math.abs(offsetX), Math.abs(offsetZ)) != radius) {
						continue;
					}
					for (int y = NetherVerticalLayout.PORTAL_SEARCH_TOP; y > PrimordianHeatEffect.FIRST_LEVEL_MAX_Y; y--) {
						BlockPos candidate = new BlockPos(centerX + offsetX, y, centerZ + offsetZ);
						if (isSafeDestination(level, candidate)) {
							return candidate;
						}
					}
				}
			}
		}
		return createArrivalPlatform(level, new BlockPos(centerX, NetherVerticalLayout.PORTAL_FALLBACK_Y, centerZ));
	}

	private static BlockPos createArrivalPlatform(ServerLevel level, BlockPos arrival) {
		BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
		for (int offsetX = -2; offsetX <= 2; offsetX++) {
			for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
				position.set(arrival.getX() + offsetX, arrival.getY() - 1, arrival.getZ() + offsetZ);
				level.setBlock(position, Blocks.NETHERRACK.defaultBlockState(), 3);
				for (int offsetY = 0; offsetY <= 3; offsetY++) {
					position.set(arrival.getX() + offsetX, arrival.getY() + offsetY, arrival.getZ() + offsetZ);
					level.setBlock(position, Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}
		return arrival;
	}

	private static boolean isSafeDestination(ServerLevel level, BlockPos position) {
		return PrimordianHeatEffect.strengthAt(position.getY()) < 0
			&& level.isEmptyBlock(position)
			&& level.isEmptyBlock(position.above())
			&& level.getBlockState(position.below()).isFaceSturdy(level, position.below(), Direction.UP);
	}

	private static boolean hasPortalSupport(Level level, BlockPos position) {
		return level.getBlockState(position.below()).canOcclude();
	}
}
