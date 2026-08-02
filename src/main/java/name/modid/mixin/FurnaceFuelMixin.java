package name.modid.mixin;

import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import name.modid.Overcharged;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.core.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractFurnaceBlockEntity.class)
public class FurnaceFuelMixin {
	@Inject(method = "isFuel", at = @At("HEAD"), cancellable = true)
	private static void allowOverchargedCoilInFuelSlot(ItemStack stack, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (stack.is(Overcharged.OVERCHARGED_COIL)) {
			callbackInfo.setReturnValue(true);
		}
	}

	@Inject(method = "canBurn", at = @At("HEAD"), cancellable = true)
	private static void preventCharcoalSmelting(RegistryAccess registryAccess, RecipeHolder<? extends AbstractCookingRecipe> recipe, NonNullList<ItemStack> slots, int maxStackSize, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (recipe != null && recipe.value().getResultItem(registryAccess).is(Items.CHARCOAL)) {
			callbackInfo.setReturnValue(false);
		}
	}

	@Inject(method = "getBurnDuration", at = @At("HEAD"), cancellable = true)
	private void setCustomFuelDurations(ItemStack stack, CallbackInfoReturnable<Integer> callbackInfo) {
		int burnDuration;
		if (stack.is(Items.LAVA_BUCKET)) {
			burnDuration = 10_000;
		} else if (stack.is(Overcharged.OVERCHARGED_COIL)) {
			burnDuration = 60_000;
		} else {
			callbackInfo.setReturnValue(0);
			return;
		}

		if ((Object) this instanceof FurnaceBlockEntity) {
			burnDuration = Math.max(1, burnDuration / 4);
		}
		callbackInfo.setReturnValue(burnDuration);
	}

	@Inject(method = "getTotalCookTime", at = @At("RETURN"), cancellable = true)
	private static void accelerateStandardFurnaceCooking(
		Level level,
		AbstractFurnaceBlockEntity furnace,
		CallbackInfoReturnable<Integer> callbackInfo
	) {
		if (furnace.getBlockState().is(Overcharged.OVERCHARGED_FURNACE)) {
			callbackInfo.setReturnValue(Math.max(1, callbackInfo.getReturnValue() / 8));
		} else if (furnace instanceof FurnaceBlockEntity) {
			callbackInfo.setReturnValue(Math.max(1, callbackInfo.getReturnValue() / 4));
		}
	}
}
