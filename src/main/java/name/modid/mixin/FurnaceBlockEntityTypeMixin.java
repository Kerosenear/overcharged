package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityType.class)
public class FurnaceBlockEntityTypeMixin {
	@Inject(method = "isValid", at = @At("HEAD"), cancellable = true)
	private void allowOverchargedFurnace(BlockState state, CallbackInfoReturnable<Boolean> callbackInfo) {
		if ((Object) this == BlockEntityType.FURNACE && state.is(Overcharged.OVERCHARGED_FURNACE)) {
			callbackInfo.setReturnValue(true);
		}
	}
}
