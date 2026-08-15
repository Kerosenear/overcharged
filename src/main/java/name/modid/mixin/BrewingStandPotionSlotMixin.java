package name.modid.mixin;

import name.modid.PotionContainers;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$PotionSlot")
public class BrewingStandPotionSlotMixin {
	@Inject(method = "mayPlaceItem", at = @At("RETURN"), cancellable = true)
	private static void allowEmptyRefillableBottle(ItemStack stack, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (PotionContainers.isEmptyRefillableBottle(stack)) {
			callbackInfo.setReturnValue(true);
		}
	}
}
