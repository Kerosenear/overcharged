package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityType.class)
public class BrewingStandBlockEntityTypeMixin {
	@Inject(method = "isValid", at = @At("HEAD"), cancellable = true)
	private void allowBasicBrewingStand(BlockState state, CallbackInfoReturnable<Boolean> callbackInfo) {
		if ((Object) this == BlockEntityType.BREWING_STAND && state.is(Overcharged.BASIC_BREWING_STAND)) {
			callbackInfo.setReturnValue(true);
		}
	}
}
