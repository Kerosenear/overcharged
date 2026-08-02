package name.modid.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class GoldenHelmetDurabilityMixin {
	@Inject(method = "getMaxDamage", at = @At("HEAD"), cancellable = true)
	private void useIronHelmetDurability(CallbackInfoReturnable<Integer> callbackInfo) {
		ItemStack stack = (ItemStack) (Object) this;
		if (stack.is(Items.GOLDEN_HELMET)) {
			callbackInfo.setReturnValue(Items.IRON_HELMET.getDefaultInstance().getMaxDamage());
		}
	}
}
