package name.modid.client.mixin;

import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class DirectionalSprintMixin {
	@Inject(method = "hasEnoughImpulseToStartSprinting", at = @At("HEAD"), cancellable = true)
	private void allowSprintInAnyDirection(CallbackInfoReturnable<Boolean> callbackInfo) {
		LocalPlayer player = (LocalPlayer) (Object) this;
		Input input = player.input;
		callbackInfo.setReturnValue(input.forwardImpulse != 0.0F || input.leftImpulse != 0.0F);
	}

	@Redirect(
		method = "aiStep",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/Input;hasForwardImpulse()Z")
	)
	private boolean treatAllDirectionalMovementAsForward(Input input) {
		return input.forwardImpulse != 0.0F || input.leftImpulse != 0.0F;
	}
}
