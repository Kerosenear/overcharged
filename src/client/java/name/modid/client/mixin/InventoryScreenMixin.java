package name.modid.client.mixin;

import name.modid.DepositEnderChestPayload;
import name.modid.PlayerValuables;
import name.modid.ValuableStorage;
import name.modid.ValuableStoragePayload;
import name.modid.client.EnderChestClientState;
import name.modid.client.StashButton;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
	@Unique
	private int overcharged$valuableClickButton = -1;

	private static final ResourceLocation SLOT_SPRITE =
		ResourceLocation.fromNamespaceAndPath("overcharged", "container/inventory_slot");
	private static final int[][] EXTRA_CRAFTING_SLOTS = {
		{134, 18},
		{134, 36},
		{98, 54},
		{116, 54},
		{134, 54}
	};
	private static final ResourceLocation VALUABLES_UI =
		ResourceLocation.fromNamespaceAndPath("overcharged", "textures/gui/valuables_ui.png");
	private static final ResourceLocation VALUABLES_UI_EXTRA =
		ResourceLocation.fromNamespaceAndPath("overcharged", "textures/gui/valuables_ui_extra.png");
	private static final int VALUABLES_WIDTH = 91;
	private static final int VALUABLES_HEIGHT = 28;
	private static final int[] VALUABLE_SLOT_X = {5, 26, 47, 68};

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
		renderValuables(graphics, screen);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void clickValuableSlot(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (button != 0 && button != 1 || !isValuablesVisible()) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}
		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) this;
		int panelX = screen.overcharged$getLeftPos() + 176 - VALUABLES_WIDTH;
		int panelY = screen.overcharged$getTopPos() - VALUABLES_HEIGHT;
		for (int slot = 0; slot < PlayerValuables.SLOT_COUNT; slot++) {
			int slotX = panelX + VALUABLE_SLOT_X[slot];
			int slotY = panelY + 6;
			if (mouseX < slotX || mouseX >= slotX + 16 || mouseY < slotY || mouseY >= slotY + 16) {
				continue;
			}
			ItemStack carried = minecraft.player.containerMenu.getCarried();
			boolean deposit = carried.is(ValuableStorage.itemFor(slot));
			boolean withdraw = carried.isEmpty();
			if (!deposit && !withdraw) {
				return;
			}
			int amount = button == 1 ? 1 : (deposit ? carried.getCount() : 64);
			ClientPlayNetworking.send(new ValuableStoragePayload(slot, withdraw, amount));
			applyLocalValuableInteraction(minecraft, slot, withdraw, amount);
			overcharged$valuableClickButton = button;
			callbackInfo.setReturnValue(true);
			return;
		}
	}

	@Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
	private void releaseValuableSlot(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (button != overcharged$valuableClickButton) {
			return;
		}
		overcharged$valuableClickButton = -1;
		callbackInfo.setReturnValue(true);
	}

	private void renderValuables(GuiGraphics graphics, AbstractContainerScreenAccessor screen) {
		if (!isValuablesVisible()) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}
		int panelX = screen.overcharged$getLeftPos() + 176 - VALUABLES_WIDTH;
		int panelY = screen.overcharged$getTopPos() - VALUABLES_HEIGHT;
		graphics.blit(VALUABLES_UI, panelX, panelY, 0, 0, VALUABLES_WIDTH, VALUABLES_HEIGHT, 256, 256);
		PlayerValuables valuables = (PlayerValuables) minecraft.player;
		for (int slot = 0; slot < PlayerValuables.SLOT_COUNT; slot++) {
			if (valuables.overcharged$getValuableCount(slot) <= 0) {
				graphics.blit(VALUABLES_UI_EXTRA, panelX + slot * 21, panelY, slot * 21, 0, 21, VALUABLES_HEIGHT, 256, 256);
			}
		}
		for (int slot = 0; slot < PlayerValuables.SLOT_COUNT; slot++) {
			int count = valuables.overcharged$getValuableCount(slot);
			if (count <= 0) {
				continue;
			}
			int itemX = panelX + VALUABLE_SLOT_X[slot];
			int itemY = panelY + 6;
			ItemStack stack = new ItemStack(ValuableStorage.itemFor(slot));
			graphics.renderItem(stack, itemX, itemY);
			String amount = Integer.toString(count);
			graphics.pose().pushPose();
			graphics.pose().translate(0.0F, 0.0F, 300.0F);
			graphics.drawString(minecraft.font, amount, itemX + 16 - minecraft.font.width(amount), itemY + 10, 0xFFFFFFFF, true);
			graphics.pose().popPose();
		}
	}

	private static void applyLocalValuableInteraction(Minecraft minecraft, int slot, boolean withdraw, int requestedAmount) {
		PlayerValuables valuables = (PlayerValuables) minecraft.player;
		ItemStack carried = minecraft.player.containerMenu.getCarried();
		if (withdraw) {
			int freeSpace = carried.isEmpty()
				? ValuableStorage.itemFor(slot).getDefaultInstance().getMaxStackSize()
				: carried.getMaxStackSize() - carried.getCount();
			int moved = Math.min(Math.min(requestedAmount, freeSpace), valuables.overcharged$getValuableCount(slot));
			if (moved <= 0) {
				return;
			}
			valuables.overcharged$setValuableCount(slot, valuables.overcharged$getValuableCount(slot) - moved);
			if (carried.isEmpty()) {
				minecraft.player.containerMenu.setCarried(new ItemStack(ValuableStorage.itemFor(slot), moved));
			} else {
				carried.grow(moved);
				minecraft.player.containerMenu.setCarried(carried);
			}
		} else {
			int moved = Math.min(requestedAmount, carried.getCount());
			if (moved <= 0) {
				return;
			}
			valuables.overcharged$addValuable(slot, moved);
			carried.shrink(moved);
			minecraft.player.containerMenu.setCarried(carried);
		}
	}

	private boolean isCreativeScreen() {
		return (Object) this instanceof CreativeModeInventoryScreen;
	}

	private boolean isValuablesVisible() {
		return !isCreativeScreen()
			&& ((RecipeUpdateListener) (Object) this).getRecipeBookComponent().isVisible();
	}
}
