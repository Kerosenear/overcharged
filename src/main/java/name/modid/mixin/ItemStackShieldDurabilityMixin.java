package name.modid.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class ItemStackShieldDurabilityMixin {
	@Inject(method = "getMaxDamage", at = @At("HEAD"), cancellable = true)
	private void reduceVanillaShieldDurability(CallbackInfoReturnable<Integer> callbackInfo) {
		if (((ItemStack) (Object) this).is(Items.SHIELD)) {
			callbackInfo.setReturnValue(269);
		}
	}
}
