package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class OvervorldChorusFruitItem extends Item {
	private static final int USE_DURATION_TICKS = 140;

	public OvervorldChorusFruitItem(Properties properties) {
		super(properties);
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return USE_DURATION_TICKS;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		ItemStack result = super.finishUsingItem(stack, level, entity);
		if (level.isClientSide || level.dimension() != Level.NETHER || !(entity instanceof ServerPlayer player)) {
			return result;
		}

		NetherPortalOriginHolder originHolder = (NetherPortalOriginHolder) player;
		originHolder.overcharged$getNetherPortalOrigin().ifPresent(origin -> {
			ServerLevel destinationLevel = level.getServer().getLevel(origin.dimension());
			if (destinationLevel == null) {
				return;
			}

			BlockPos destination = findSafeDestination(destinationLevel, origin.position());
			player.teleportTo(
				destinationLevel,
				destination.getX() + 0.5D,
				destination.getY(),
				destination.getZ() + 0.5D,
				player.getYRot(),
				player.getXRot()
			);
		});
		return result;
	}

	private static BlockPos findSafeDestination(ServerLevel level, BlockPos portalPosition) {
		for (int verticalOffset = 0; verticalOffset <= 4; verticalOffset++) {
			for (int horizontalOffsetX = -3; horizontalOffsetX <= 3; horizontalOffsetX++) {
				for (int horizontalOffsetZ = -3; horizontalOffsetZ <= 3; horizontalOffsetZ++) {
					BlockPos candidate = portalPosition.offset(horizontalOffsetX, verticalOffset, horizontalOffsetZ);
					if (level.isEmptyBlock(candidate)
						&& level.isEmptyBlock(candidate.above())
						&& level.getBlockState(candidate.below()).isFaceSturdy(level, candidate.below(), Direction.UP)) {
						return candidate;
					}
				}
			}
		}
		return portalPosition.above(2);
	}
}
