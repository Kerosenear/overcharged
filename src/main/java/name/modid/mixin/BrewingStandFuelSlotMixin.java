package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$FuelSlot")
public abstract class BrewingStandFuelSlotMixin extends Slot {
	private BrewingStandFuelSlotMixin() {
		super(null, 0, 0, 0);
	}

	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void validateFuelForStand(ItemStack stack, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (container instanceof BrewingStandBlockEntity brewingStand) {
			callbackInfo.setReturnValue(brewingStand.getBlockState().is(Overcharged.BASIC_BREWING_STAND)
				? stack.is(Items.REDSTONE)
				: stack.is(Items.BLAZE_POWDER) || stack.is(Overcharged.REDSTONE_DUST));
			return;
		}
		if (stack.is(Overcharged.REDSTONE_DUST)) {
			callbackInfo.setReturnValue(true);
		}
	}

	@Inject(method = "mayPlaceItem", at = @At("RETURN"), cancellable = true)
	private static void routeRedstoneToFuelSlot(ItemStack stack, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (stack.is(Overcharged.REDSTONE_DUST)) {
			callbackInfo.setReturnValue(true);
		}
	}
}
