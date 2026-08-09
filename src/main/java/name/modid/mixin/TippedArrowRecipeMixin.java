package name.modid.mixin;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.TippedArrowRecipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TippedArrowRecipe.class)
public class TippedArrowRecipeMixin {
	@Inject(method = "matches", at = @At("HEAD"), cancellable = true)
	private void allowAllPotionTypes(
		CraftingInput input,
		Level level,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if (input.width() != 3 || input.height() != 3) {
			callbackInfo.setReturnValue(false);
			return;
		}

		for (int y = 0; y < 3; y++) {
			for (int x = 0; x < 3; x++) {
				ItemStack stack = input.getItem(x, y);
				if (stack.isEmpty() || (x == 1 && y == 1 ? !isPotion(stack) : !stack.is(Items.ARROW))) {
					callbackInfo.setReturnValue(false);
					return;
				}
			}
		}

		callbackInfo.setReturnValue(true);
	}

	@Inject(method = "assemble", at = @At("HEAD"), cancellable = true)
	private void craftTwelveTippedArrows(
		CraftingInput input,
		HolderLookup.Provider provider,
		CallbackInfoReturnable<ItemStack> callbackInfo
	) {
		ItemStack potion = input.getItem(1, 1);
		if (!isPotion(potion)) {
			callbackInfo.setReturnValue(ItemStack.EMPTY);
			return;
		}

		ItemStack result = new ItemStack(Items.TIPPED_ARROW, 12);
		result.set(DataComponents.POTION_CONTENTS, potion.get(DataComponents.POTION_CONTENTS));
		callbackInfo.setReturnValue(result);
	}

	private static boolean isPotion(ItemStack stack) {
		return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
	}
}
