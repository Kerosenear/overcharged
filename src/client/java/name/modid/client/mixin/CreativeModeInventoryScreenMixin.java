package name.modid.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public class CreativeModeInventoryScreenMixin {
	@org.spongepowered.asm.mixin.Shadow
	private static CreativeModeTab selectedTab;

	@ModifyConstant(
		method = "slotClicked",
		constant = @Constant(intValue = 36),
		require = 3
	)
	private int shiftCreativePacketHotbarStart(int original) {
		return 32;
	}

	@ModifyConstant(
		method = "handleHotbarLoadOrSave",
		constant = @Constant(intValue = 36),
		require = 1
	)
	private static int shiftSavedHotbarPacketStart(int original) {
		return 32;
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
		return 32;
	}

	@ModifyConstant(
		method = "selectTab",
		constant = @Constant(intValue = 112),
		require = 2,
		slice = @Slice(from = @At(
			value = "FIELD",
			target = "Lnet/minecraft/world/item/CreativeModeTab$Type;INVENTORY:Lnet/minecraft/world/item/CreativeModeTab$Type;"
		))
	)
	private int moveCreativeHotbarAboveRemovedRow(int original) {
		return 94;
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
		return 41;
	}

	@Inject(method = "selectTab", at = @At("TAIL"))
	private void resizeCreativeInventoryTab(CreativeModeTab tab, CallbackInfo callbackInfo) {
		int imageHeight = tab.getType() == CreativeModeTab.Type.INVENTORY ? 118 : 136;
		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) this;
		screen.overcharged$setImageHeight(imageHeight);
		screen.overcharged$setTopPos((Minecraft.getInstance().getWindow().getGuiScaledHeight() - imageHeight) / 2);
		overcharged$positionFabricPageButtons(screen);
	}

	private void overcharged$positionFabricPageButtons(AbstractContainerScreenAccessor screen) {
		for (GuiEventListener child : ((CreativeModeInventoryScreen) (Object) this).children()) {
			if (child instanceof AbstractWidget widget
				&& widget.getClass().getName().equals(
					"net.fabricmc.fabric.impl.client.itemgroup.FabricCreativeGuiComponents$ItemGroupButtonWidget"
				)) {
				widget.setY(screen.overcharged$getTopPos() + 4);
			}
		}
	}
}
