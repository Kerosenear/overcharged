package name.modid.client;

import com.mojang.blaze3d.systems.RenderSystem;
import name.modid.WeaponArrowSelectorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class WeaponArrowSelectorScreen extends AbstractContainerScreen<WeaponArrowSelectorMenu> {
	private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("overcharged", "textures/gui/quiver.png");

	public WeaponArrowSelectorScreen(WeaponArrowSelectorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = 114;
		inventoryLabelY = 10000;
		titleLabelY = 10000;
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
		graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		renderTooltip(graphics, mouseX, mouseY);
	}
}
