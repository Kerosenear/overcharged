package name.modid.client;

import name.modid.Overcharged;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class StashButton extends AbstractButton {
	private static final ResourceLocation NORMAL_TEXTURE = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"textures/gui/stash.png"
	);
	private static final ResourceLocation HOVER_TEXTURE = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"textures/gui/stash_on_hover.png"
	);
	private final Runnable action;

	public StashButton(int x, int y, Runnable action) {
		super(x, y, 20, 20, Component.translatable("tooltip.overcharged.deposit_ender_chest"));
		this.action = action;
		setTooltip(Tooltip.create(getMessage()));
	}

	@Override
	public void onPress() {
		action.run();
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		ResourceLocation texture = isHoveredOrFocused() ? HOVER_TEXTURE : NORMAL_TEXTURE;
		graphics.blit(texture, getX(), getY(), 0, 0, getWidth(), getHeight(), 20, 20);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
