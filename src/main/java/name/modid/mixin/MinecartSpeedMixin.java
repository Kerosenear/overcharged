package name.modid.mixin;

import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractMinecart.class)
public class MinecartSpeedMixin {
	@Inject(method = "getMaxSpeed", at = @At("RETURN"), cancellable = true)
	private void doubleMinecartMaximumSpeed(CallbackInfoReturnable<Double> callbackInfo) {
		callbackInfo.setReturnValue(callbackInfo.getReturnValue() * 2.0D);
	}
}
