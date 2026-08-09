package name.modid.client.mixin;

import name.modid.EnchantmentSelectionPayload;
import name.modid.EnchantingBalanceConfig;
import name.modid.EnchantingTableOptions;
import name.modid.Overcharged;
import name.modid.client.EnchantmentScreenScrollAccess;
import name.modid.client.EnchantingScreenUi;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Comparator;
import java.util.List;

@Mixin(EnchantmentScreen.class)
public class EnchantmentScreenMixin implements EnchantmentScreenScrollAccess {
	@Unique private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "textures/gui/enchanting_table.png");
	@Unique private static final int GUI_WIDTH = 176;
	@Unique private static final int GUI_HEIGHT = 148;
	@Unique private static final int OPTIONS_X = 60;
	@Unique private static final int OPTIONS_Y = 14;
	@Unique private static final int OPTIONS_WIDTH = 106;
	@Unique private static final int OPTIONS_ROW_HEIGHT = 19;
	@Unique private static final int OPTIONS_ROWS = 3;
	@Unique private static final int SCROLLBAR_X = 165;
	@Unique private static final int SCROLLBAR_Y = 14;
	@Unique private static final int SCROLLBAR_HEIGHT = 57;
	@Unique private int overcharged$optionsScroll;
	@Unique private boolean overcharged$draggingScrollbar;

	@Inject(method = "init", at = @At("TAIL"))
	private void useCompactInventoryLayout(CallbackInfo callbackInfo) {
		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) (Object) this;
		net.minecraft.world.inventory.EnchantmentMenu menu = (net.minecraft.world.inventory.EnchantmentMenu) screen.overcharged$getMenu();
		screen.overcharged$setImageHeight(GUI_HEIGHT);
		screen.overcharged$setTopPos((Minecraft.getInstance().getWindow().getGuiScaledHeight() - GUI_HEIGHT) / 2);
		setSlotPosition(menu, 0, 26, 55);
		setSlotPosition(menu, 1, -1000, -1000);
		for (int index = 2; index < 20; index++) {
			((SlotPositionAccessor) menu.getSlot(index)).overcharged$setY(84 + (index - 2) / 9 * 18);
		}
		for (int index = 20; index < 29; index++) {
			setSlotPosition(menu, index, -1000, -1000);
		}
		for (int index = 29; index < 38; index++) {
			((SlotPositionAccessor) menu.getSlot(index)).overcharged$setY(124);
		}
	}

	@Unique
	private void setSlotPosition(net.minecraft.world.inventory.EnchantmentMenu menu, int index, int x, int y) {
		SlotPositionAccessor slot = (SlotPositionAccessor) menu.getSlot(index);
		slot.overcharged$setX(x);
		slot.overcharged$setY(y);
	}

	@Inject(method = "renderBg", at = @At("HEAD"), cancellable = true)
	private void renderCustomEnchantingScreen(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo callbackInfo) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			callbackInfo.cancel();
			return;
		}

		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) (Object) this;
		int left = screen.overcharged$getLeftPos();
		int top = screen.overcharged$getTopPos();
		graphics.blit(TEXTURE, left, top, 0, 0, GUI_WIDTH, GUI_HEIGHT, 256, 256);

		ItemStack itemStack = minecraft.player.containerMenu.getSlot(0).getItem();
		renderAvailableEnchantments(graphics, minecraft, itemStack, left, top, mouseX, mouseY);
		callbackInfo.cancel();
	}

	@Unique
	private void renderAvailableEnchantments(GuiGraphics graphics, Minecraft minecraft, ItemStack itemStack, int left, int top, int mouseX, int mouseY) {
		List<Holder<Enchantment>> enchantments = EnchantingTableOptions.forItem(minecraft.level.registryAccess(), itemStack);
		int maxScroll = Math.max(0, enchantments.size() - OPTIONS_ROWS);
		overcharged$optionsScroll = Math.clamp(overcharged$optionsScroll, 0, maxScroll);
		int enchantmentCount = EnchantingTableOptions.enchantmentCount(itemStack);
		boolean canEnchant = !itemStack.isEmpty()
			&& !EnchantingTableOptions.isAtEnchantmentLimit(itemStack)
			&& minecraft.player.experienceLevel >= EnchantingBalanceConfig.getRequiredLevel(itemStack, enchantmentCount);

		for (int row = 0; row < OPTIONS_ROWS && overcharged$optionsScroll + row < enchantments.size(); row++) {
			int y = top + OPTIONS_Y + row * OPTIONS_ROW_HEIGHT;
			boolean hovered = mouseX >= left + OPTIONS_X && mouseX < left + OPTIONS_X + OPTIONS_WIDTH
				&& mouseY >= y && mouseY < y + OPTIONS_ROW_HEIGHT;
			if (hovered && canEnchant) {
				graphics.fill(left + OPTIONS_X + 1, y + 1, left + OPTIONS_X + OPTIONS_WIDTH - 1, y + OPTIONS_ROW_HEIGHT - 1, 0x506D6A4A);
			}
			String name = Enchantment.getFullname(enchantments.get(overcharged$optionsScroll + row), 1).getString();
			int color = canEnchant ? (hovered ? 0xFFFF80 : 0xE0E0E0) : 0x777777;
			graphics.drawString(minecraft.font, minecraft.font.plainSubstrByWidth(name, OPTIONS_WIDTH - 8), left + OPTIONS_X + 4, y + 6, color, false);
		}

		if (maxScroll > 0) {
			int thumbHeight = Math.max(8, SCROLLBAR_HEIGHT * OPTIONS_ROWS / enchantments.size());
			int thumbRange = SCROLLBAR_HEIGHT - thumbHeight;
			int thumbOffset = Math.round((float) overcharged$optionsScroll / maxScroll * thumbRange);
			graphics.fill(left + SCROLLBAR_X + 1, top + SCROLLBAR_Y + thumbOffset, left + SCROLLBAR_X + 2, top + SCROLLBAR_Y + thumbOffset + thumbHeight, 0xFFB59C96);
		}
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void selectEnchantment(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (button != 0) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) (Object) this;
		int left = screen.overcharged$getLeftPos();
		int top = screen.overcharged$getTopPos();
		if (EnchantingScreenUi.isInside(mouseX, mouseY, left + SCROLLBAR_X - 2, top + SCROLLBAR_Y, 6, SCROLLBAR_HEIGHT)) {
			overcharged$draggingScrollbar = true;
			EnchantingScreenUi.updateOptionsScroll((EnchantmentScreen) (Object) this, mouseY, top);
			callbackInfo.setReturnValue(true);
			return;
		}
		if (!EnchantingScreenUi.isInside(mouseX, mouseY, left + OPTIONS_X, top + OPTIONS_Y, OPTIONS_WIDTH, OPTIONS_ROWS * OPTIONS_ROW_HEIGHT)) {
			return;
		}

		ItemStack itemStack = minecraft.player.containerMenu.getSlot(0).getItem();
		List<Holder<Enchantment>> enchantments = EnchantingTableOptions.forItem(minecraft.level.registryAccess(), itemStack);
		int row = (int) ((mouseY - (top + OPTIONS_Y)) / OPTIONS_ROW_HEIGHT);
		int index = overcharged$optionsScroll + row;
		boolean canEnchant = !EnchantingTableOptions.isAtEnchantmentLimit(itemStack)
			&& minecraft.player.experienceLevel >= EnchantingBalanceConfig.getRequiredLevel(itemStack, EnchantingTableOptions.enchantmentCount(itemStack));
		if (canEnchant && index >= 0 && index < enchantments.size()) {
			ClientPlayNetworking.send(new EnchantmentSelectionPayload(
				minecraft.player.containerMenu.containerId,
				minecraft.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getKey(enchantments.get(index).value())
			));
		}
		callbackInfo.setReturnValue(true);
	}

	@Override
	public int overcharged$getOptionsScroll() {
		return overcharged$optionsScroll;
	}

	@Override
	public void overcharged$setOptionsScroll(int optionsScroll) {
		overcharged$optionsScroll = optionsScroll;
	}

	@Override
	public boolean overcharged$isDraggingScrollbar() {
		return overcharged$draggingScrollbar;
	}

	@Override
	public void overcharged$setDraggingScrollbar(boolean draggingScrollbar) {
		overcharged$draggingScrollbar = draggingScrollbar;
	}
}
