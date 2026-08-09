package name.modid.client;

import name.modid.EnchantingTableOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.List;

public final class EnchantingScreenUi {
	private static final int OPTIONS_ROWS = 3;
	private static final int SCROLLBAR_Y = 14;
	private static final int SCROLLBAR_HEIGHT = 57;

	private EnchantingScreenUi() {
	}

	public static void updateOptionsScroll(EnchantmentScreen screen, double mouseY, int top) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		EnchantmentScreenScrollAccess scrollAccess = (EnchantmentScreenScrollAccess) screen;
		List<Holder<Enchantment>> enchantments = EnchantingTableOptions.forItem(
			minecraft.level.registryAccess(), minecraft.player.containerMenu.getSlot(0).getItem());
		int maxScroll = Math.max(0, enchantments.size() - OPTIONS_ROWS);
		if (maxScroll == 0) {
			scrollAccess.overcharged$setOptionsScroll(0);
			return;
		}
		int thumbHeight = Math.max(8, SCROLLBAR_HEIGHT * OPTIONS_ROWS / enchantments.size());
		int thumbRange = SCROLLBAR_HEIGHT - thumbHeight;
		float progress = (float) (mouseY - (top + SCROLLBAR_Y) - thumbHeight / 2.0) / thumbRange;
		scrollAccess.overcharged$setOptionsScroll(Math.round(Math.clamp(progress, 0.0F, 1.0F) * maxScroll));
	}

	public static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}
}
