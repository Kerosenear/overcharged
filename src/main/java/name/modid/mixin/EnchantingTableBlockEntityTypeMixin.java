package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityType.class)
public class EnchantingTableBlockEntityTypeMixin {
	@Inject(method = "isValid", at = @At("HEAD"), cancellable = true)
	private void allowUnstableEnchantingTable(BlockState state, CallbackInfoReturnable<Boolean> callbackInfo) {
		if ((Object) this == BlockEntityType.ENCHANTING_TABLE
			&& state.is(Overcharged.UNSTABLE_ENCHANTING_TABLE)) {
			callbackInfo.setReturnValue(true);
		}
	}
}
