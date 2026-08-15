package name.modid.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class PotionStackSizeMixin {
	@Inject(method = "getMaxStackSize", at = @At("RETURN"), cancellable = true)
	private void allowPotionBottleStacks(CallbackInfoReturnable<Integer> callbackInfo) {
		if (((ItemStack) (Object) this).is(Items.POTION)) {
			callbackInfo.setReturnValue(3);
		} else if (((ItemStack) (Object) this).is(Items.SPLASH_POTION)) {
			callbackInfo.setReturnValue(16);
		}
	}
}
