package name.modid.mixin;

import name.modid.CarriedBlockEntityDataHolder;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanLeaveBlockGoal")
public class EnderManLeaveBlockGoalMixin {
	@Shadow
	@Final
	private EnderMan enderman;

	@Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
	private void keepSpawnerUntilMarkedPlacement(CallbackInfoReturnable<Boolean> callbackInfo) {
		CarriedBlockEntityDataHolder dataHolder = (CarriedBlockEntityDataHolder) enderman;
		if (dataHolder.overcharged$getCarriedBlockEntityData() != null) {
			callbackInfo.setReturnValue(false);
		}
	}
}
