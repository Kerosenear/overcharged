package name.modid.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class FoodStackSizeMixin {
	@Inject(method = "getMaxStackSize", at = @At("HEAD"), cancellable = true)
	private void setFoodStackSize(CallbackInfoReturnable<Integer> callbackInfo) {
		ItemStack stack = (ItemStack) (Object) this;
		if (stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SPIDER_EYE)) {
			callbackInfo.setReturnValue(64);
		} else if (stack.has(DataComponents.FOOD)) {
			callbackInfo.setReturnValue(6);
		}
	}
}
