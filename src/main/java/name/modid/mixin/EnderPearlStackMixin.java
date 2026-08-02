package name.modid.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.BucketItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class EnderPearlStackMixin {
	@Inject(method = "getMaxStackSize", at = @At("HEAD"), cancellable = true)
	private void increaseEnderPearlStackSize(CallbackInfoReturnable<Integer> callbackInfo) {
		ItemStack stack = (ItemStack) (Object) this;
		if (stack.is(Items.ENDER_PEARL)) {
			callbackInfo.setReturnValue(100);
		} else if (isFilledBucket(stack)) {
			callbackInfo.setReturnValue(3);
		}
	}

	private static boolean isFilledBucket(ItemStack stack) {
		return stack.getItem() != Items.BUCKET
			&& (stack.getItem() instanceof BucketItem || stack.getItem().getCraftingRemainingItem() == Items.BUCKET);
	}
}
