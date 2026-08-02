package name.modid.client.mixin;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(CreativeModeInventoryScreen.class)
public class CreativeModeInventoryScreenMixin {
	@ModifyConstant(
		method = "slotClicked",
		constant = @Constant(intValue = 36),
		require = 3
	)
	private int shiftCreativePacketHotbarStart(int original) {
		return 41;
	}

	@ModifyConstant(
		method = "handleHotbarLoadOrSave",
		constant = @Constant(intValue = 36),
		require = 1
	)
	private static int shiftSavedHotbarPacketStart(int original) {
		return 41;
	}

	@ModifyConstant(
		method = "selectTab",
		constant = @Constant(intValue = 5),
		slice = @Slice(from = @At(
			value = "FIELD",
			target = "Lnet/minecraft/world/item/CreativeModeTab$Type;INVENTORY:Lnet/minecraft/world/item/CreativeModeTab$Type;"
		))
	)
	private int shiftHiddenAndArmorSlotStart(int original) {
		return 10;
	}

	@ModifyConstant(
		method = "selectTab",
		constant = @Constant(intValue = 9, ordinal = 0),
		slice = @Slice(from = @At(
			value = "FIELD",
			target = "Lnet/minecraft/world/item/CreativeModeTab$Type;INVENTORY:Lnet/minecraft/world/item/CreativeModeTab$Type;"
		))
	)
	private int shiftArmorSlotEnd(int original) {
		return 14;
	}

	@ModifyConstant(
		method = "selectTab",
		constant = @Constant(intValue = 9, ordinal = 1),
		slice = @Slice(from = @At(
			value = "FIELD",
			target = "Lnet/minecraft/world/item/CreativeModeTab$Type;INVENTORY:Lnet/minecraft/world/item/CreativeModeTab$Type;"
		))
	)
	private int shiftInventoryLayoutOffset(int original) {
		return 14;
	}

	@ModifyConstant(
		method = "selectTab",
		constant = @Constant(intValue = 36),
		slice = @Slice(from = @At(
			value = "FIELD",
			target = "Lnet/minecraft/world/item/CreativeModeTab$Type;INVENTORY:Lnet/minecraft/world/item/CreativeModeTab$Type;"
		))
	)
	private int shiftCreativeHotbarStart(int original) {
		return 41;
	}

	@ModifyConstant(
		method = "selectTab",
		constant = @Constant(intValue = 45),
		slice = @Slice(from = @At(
			value = "FIELD",
			target = "Lnet/minecraft/world/item/CreativeModeTab$Type;INVENTORY:Lnet/minecraft/world/item/CreativeModeTab$Type;"
		))
	)
	private int shiftCreativeOffhandSlot(int original) {
		return 50;
	}
}
