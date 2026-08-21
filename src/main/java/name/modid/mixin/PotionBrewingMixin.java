package name.modid.mixin;

import name.modid.PotionRestrictions;
import name.modid.PotionContainers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionBrewing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PotionBrewing.class)
public class PotionBrewingMixin {
	@Inject(method = "hasMix", at = @At("HEAD"), cancellable = true)
	private void blockDisabledPotionMixes(ItemStack potion, ItemStack ingredient, CallbackInfoReturnable<Boolean> callbackInfo) {
		PotionBrewing brewing = (PotionBrewing) (Object) this;
		if (PotionContainers.isEmptyRefillableBottle(potion) && brewing.isIngredient(ingredient)) {
			callbackInfo.setReturnValue(true);
			return;
		}
		if (PotionRestrictions.isBlockedBrewingIngredient(ingredient)
			|| PotionRestrictions.isBlockedPotion(potion)
			|| PotionRestrictions.isBlockedBasePotionRecipe(potion, ingredient)
			|| PotionRestrictions.createsBlockedPotion(brewing, potion, ingredient)) {
			callbackInfo.setReturnValue(false);
		}
	}

	@Inject(method = "mix", at = @At("HEAD"), cancellable = true)
	private void refillRegenerationPotion(ItemStack ingredient, ItemStack potion, CallbackInfoReturnable<ItemStack> callbackInfo) {
		PotionBrewing brewing = (PotionBrewing) (Object) this;
		if (PotionContainers.isEmptyRefillableBottle(potion) && brewing.isIngredient(ingredient)) {
			callbackInfo.setReturnValue(PotionContainers.createRefilledRegenerationPotion());
		}
	}
}
