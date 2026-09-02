package name.modid.mixin;

import name.modid.FishingHookState;
import name.modid.Overcharged;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FishingHook.class)
public abstract class FishingHookMixin implements FishingHookState {
	@Shadow private int nibble;
	@Shadow private int timeUntilLured;
	@Shadow private int timeUntilHooked;
	@Shadow private boolean biting;
	@Shadow @Final private static EntityDataAccessor<Boolean> DATA_BITING;

	@Unique private boolean overcharged$lavaCapable;
	@Unique private boolean overcharged$caughtWake;
	@Unique private int overcharged$catchWindow;
	@Unique private boolean overcharged$wrongFluidDamageApplied;

	@Inject(method = "shouldStopFishing", at = @At("HEAD"), cancellable = true)
	private void keepBlazeFishingRodHook(Player player, CallbackInfoReturnable<Boolean> callbackInfo) {
		boolean holdsBlazeRod = player.getMainHandItem().is(Overcharged.BLAZE_FISHING_ROD)
			|| player.getOffhandItem().is(Overcharged.BLAZE_FISHING_ROD);
		if (!holdsBlazeRod) {
			return;
		}
		FishingHook hook = (FishingHook) (Object) this;
		boolean shouldStop = player.isRemoved() || !player.isAlive() || hook.distanceToSqr(player) > 1024.0D;
		if (shouldStop) {
			hook.discard();
		}
		callbackInfo.setReturnValue(shouldStop);
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void floatOnLava(CallbackInfo callbackInfo) {
		FishingHook hook = (FishingHook) (Object) this;
		Level level = hook.level();
		BlockPos fluidPos = hook.blockPosition();
		if (!level.getFluidState(fluidPos).is(FluidTags.LAVA)) {
			fluidPos = fluidPos.below();
			if (!level.getFluidState(fluidPos).is(FluidTags.LAVA)) {
				return;
			}
			FluidState fluidBelow = level.getFluidState(fluidPos);
			double nearbySurfaceY = fluidPos.getY() + fluidBelow.getHeight(level, fluidPos);
			if (hook.getY() > nearbySurfaceY + 0.15D) {
				return;
			}
		}

		BlockPos surfaceBlock = fluidPos;
		for (int blocks = 0; blocks < 64 && level.getFluidState(surfaceBlock.above()).is(FluidTags.LAVA); blocks++) {
			surfaceBlock = surfaceBlock.above();
		}
		FluidState surfaceFluid = level.getFluidState(surfaceBlock);
		double surfaceY = surfaceBlock.getY() + surfaceFluid.getHeight(level, surfaceBlock) + 0.02D;
		Vec3 movement = hook.getDeltaMovement();
		hook.setPos(hook.getX(), surfaceY, hook.getZ());
		hook.setDeltaMovement(movement.x * 0.8D, 0.0D, movement.z * 0.8D);
		hook.clearFire();
	}

	@Override
	public void overcharged$setLavaCapable(boolean lavaCapable) {
		overcharged$lavaCapable = lavaCapable;
	}

	@Override
	public boolean overcharged$isLavaCapable() {
		return overcharged$lavaCapable;
	}

	@Override
	public void overcharged$catchWake() {
		overcharged$caughtWake = true;
		overcharged$catchWindow = 30;
		overcharged$keepCatchAlive();
	}

	@Override
	public boolean overcharged$hasCaughtWake() {
		return overcharged$caughtWake && overcharged$catchWindow > 0;
	}

	@Override
	public void overcharged$keepCatchAlive() {
		if (!overcharged$caughtWake || overcharged$catchWindow-- <= 0) {
			overcharged$caughtWake = false;
			return;
		}
		nibble = 10;
		biting = true;
		((FishingHook) (Object) this).getEntityData().set(DATA_BITING, true);
	}

	@Override
	public void overcharged$suppressVanillaBite() {
		if (overcharged$caughtWake) {
			return;
		}
		nibble = 0;
		timeUntilLured = 0;
		timeUntilHooked = 0;
		biting = false;
		((FishingHook) (Object) this).getEntityData().set(DATA_BITING, false);
	}

	@Override
	public boolean overcharged$markWrongFluid() {
		if (overcharged$wrongFluidDamageApplied) {
			return false;
		}
		overcharged$wrongFluidDamageApplied = true;
		return true;
	}
}
