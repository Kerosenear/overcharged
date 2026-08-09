package name.modid.mixin;

import name.modid.TableOnlyRecipes;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InventoryMenu.class)
public class InventoryMenuMixin {
	@Shadow
	@Final
	private CraftingContainer craftSlots;

	@Shadow
	@Final
	private ResultContainer resultSlots;

	@Shadow
	@Final
	private Player owner;

	@ModifyConstant(method = "<init>", constant = @Constant(intValue = 2), require = 5)
	private int expandCraftingGridDimensions(int original) {
		return 3;
	}

	@ModifyConstant(method = "<init>", constant = @Constant(intValue = 3), require = 1)
	private int removeThirdInventoryRow(int original) {
		return 2;
	}

	@ModifyConstant(method = "<init>", constant = @Constant(intValue = 142), require = 1)
	private int moveHotbarIntoRemovedInventoryRow(int original) {
		return 124;
	}

	@Inject(method = "getSize", at = @At("HEAD"), cancellable = true)
	private void includeExpandedCraftingSlots(CallbackInfoReturnable<Integer> callbackInfo) {
		callbackInfo.setReturnValue(10);
	}

	@Inject(method = "slotsChanged", at = @At("HEAD"), cancellable = true)
	private void blockTableOnlyCraftingInInventory(Container container, CallbackInfo callbackInfo) {
		RecipeHolder<CraftingRecipe> recipe = owner.level()
			.getRecipeManager()
			.getRecipeFor(RecipeType.CRAFTING, craftSlots.asCraftInput(), owner.level())
			.orElse(null);
		if (recipe != null && TableOnlyRecipes.contains(recipe.id())) {
			resultSlots.clearContent();
			callbackInfo.cancel();
		}
	}

	@Inject(method = "recipeMatches", at = @At("HEAD"), cancellable = true)
	private void hideTableOnlyRecipeMatches(
		RecipeHolder<CraftingRecipe> recipe,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if (TableOnlyRecipes.contains(recipe.id())) {
			callbackInfo.setReturnValue(false);
		}
	}

	@ModifyConstant(method = "quickMoveStack", constant = @Constant(intValue = 5))
	private int shiftCraftingSlotEnd(int original) {
		return 10;
	}

	@ModifyConstant(method = "quickMoveStack", constant = @Constant(intValue = 8))
	private int shiftArmorSlotFormula(int original) {
		return 13;
	}

	@ModifyConstant(method = "quickMoveStack", constant = @Constant(intValue = 9))
	private int shiftInventorySlotStart(int original) {
		return 14;
	}

	@ModifyConstant(method = "quickMoveStack", constant = @Constant(intValue = 36))
	private int shiftHotbarSlotStart(int original) {
		return 32;
	}

	@ModifyConstant(method = "quickMoveStack", constant = @Constant(intValue = 45))
	private int shiftOffhandSlotIndex(int original) {
		return 41;
	}

	@ModifyConstant(method = "quickMoveStack", constant = @Constant(intValue = 46))
	private int shiftMenuSlotEnd(int original) {
		return 42;
	}

	@ModifyConstant(method = "isHotbarSlot", constant = @Constant(intValue = 36))
	private static int shiftHotbarPredicateStart(int original) {
		return 32;
	}

	@ModifyConstant(method = "isHotbarSlot", constant = @Constant(intValue = 45))
	private static int shiftHotbarPredicateEndAndOffhand(int original) {
		return 41;
	}
}
