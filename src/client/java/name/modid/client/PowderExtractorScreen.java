package name.modid.client;

import com.mojang.blaze3d.systems.RenderSystem;
import name.modid.PowderExtractorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class PowderExtractorScreen extends AbstractContainerScreen<PowderExtractorMenu> {
	private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("overcharged", "textures/gui/powder_extractor.png");

	public PowderExtractorScreen(PowderExtractorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = 146;
		inventoryLabelY = 10000;
		titleLabelY = 10000;
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
		graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
		int units = menu.fluidUnits();
		if (units <= 0) {
			return;
		}
		int height = units * 10;
		int y = topPos + 69 - height;
		graphics.fill(leftPos + 72, y, leftPos + 105, topPos + 63, 0x779463C9);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		renderTooltip(graphics, mouseX, mouseY);
	}
}
