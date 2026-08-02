package name.modid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractMinecart.class)
public class MinecartRailSafetyMixin {
	@Inject(method = "comeOffTrack", at = @At("HEAD"), cancellable = true)
	private void keepPlayerMinecartsOnRails(CallbackInfo callbackInfo) {
		AbstractMinecart minecart = (AbstractMinecart) (Object) this;
		if (minecart.level().isClientSide || !(minecart.getFirstPassenger() instanceof Player)) {
			return;
		}

		BlockPos railPosition = findNearestRail(minecart);
		if (railPosition == null) {
			return;
		}

		minecart.setPos(railPosition.getX() + 0.5D, railPosition.getY() + 0.0625D, railPosition.getZ() + 0.5D);
		minecart.setDeltaMovement(Vec3.ZERO);
		callbackInfo.cancel();
	}

	private static BlockPos findNearestRail(AbstractMinecart minecart) {
		BlockPos center = minecart.blockPosition();
		BlockPos nearest = null;
		double nearestDistance = Double.MAX_VALUE;
		for (int xOffset = -2; xOffset <= 2; xOffset++) {
			for (int yOffset = -2; yOffset <= 1; yOffset++) {
				for (int zOffset = -2; zOffset <= 2; zOffset++) {
					BlockPos candidate = center.offset(xOffset, yOffset, zOffset);
					BlockState state = minecart.level().getBlockState(candidate);
					if (!state.is(BlockTags.RAILS)) {
						continue;
					}
					double distance = candidate.distSqr(center);
					if (distance < nearestDistance) {
						nearest = candidate.immutable();
						nearestDistance = distance;
					}
				}
			}
		}
		return nearest;
	}
}
