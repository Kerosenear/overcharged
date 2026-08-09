package name.modid.client.mixin;

import name.modid.DepositEnderChestPayload;
import name.modid.client.EnderChestClientState;
import name.modid.client.StashButton;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
	private static final ResourceLocation SLOT_SPRITE =
		ResourceLocation.fromNamespaceAndPath("overcharged", "container/inventory_slot");
	private static final int[][] EXTRA_CRAFTING_SLOTS = {
		{134, 18},
		{134, 36},
		{98, 54},
		{116, 54},
		{134, 54}
	};

	@ModifyConstant(method = {"init", "method_19891"}, constant = @Constant(intValue = 104))
	private int moveRecipeBookButtonBesideCraftingGrid(int original) {
		return 152;
	}

	@Inject(method = "init", at = @At("HEAD"))
	private void reduceInventoryScreenHeight(CallbackInfo callbackInfo) {
		((AbstractContainerScreenAccessor) this).overcharged$setImageHeight(148);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void addEnderChestDepositButton(CallbackInfo callbackInfo) {
		if (!EnderChestClientState.isAvailable()) {
			return;
		}
		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) this;
		((ScreenWidgetAdder) (Object) this).overcharged$addRenderableWidget(new StashButton(
			screen.overcharged$getLeftPos() - StashButton.SIZE - 2,
			screen.overcharged$getTopPos(),
			InventoryScreenMixin::hasCarriedItem,
			EnderChestClientState::isStashCooldownActive,
			() -> ClientPlayNetworking.send(new DepositEnderChestPayload())
		));
	}

	private static boolean hasCarriedItem() {
		return Minecraft.getInstance().player != null
			&& !Minecraft.getInstance().player.containerMenu.getCarried().isEmpty();
	}

	@Inject(method = "renderBg", at = @At("TAIL"))
	private void renderExpandedCraftingSlots(
		GuiGraphics graphics,
		float partialTick,
		int mouseX,
		int mouseY,
		CallbackInfo callbackInfo
	) {
		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) this;
		for (int[] slot : EXTRA_CRAFTING_SLOTS) {
			graphics.blitSprite(
				SLOT_SPRITE,
				screen.overcharged$getLeftPos() + slot[0] - 1,
				screen.overcharged$getTopPos() + slot[1] - 1,
				18,
				18
			);
		}
	}
}
