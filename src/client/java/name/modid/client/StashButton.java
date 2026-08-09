package name.modid.client;

import name.modid.Overcharged;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.function.BooleanSupplier;

public final class StashButton extends AbstractButton {
	public static final int SIZE = 22;
	private static final ResourceLocation NORMAL_TEXTURE = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"textures/gui/stash.png"
	);
	private static final ResourceLocation HOVER_TEXTURE = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"textures/gui/stash_on_hover.png"
	);
	private final Runnable action;
	private final BooleanSupplier hasCarriedItem;
	private final BooleanSupplier isOnCooldown;

	public StashButton(int x, int y, BooleanSupplier hasCarriedItem, BooleanSupplier isOnCooldown, Runnable action) {
		super(x, y, SIZE, SIZE, Component.translatable("tooltip.overcharged.deposit_ender_chest"));
		this.hasCarriedItem = hasCarriedItem;
		this.isOnCooldown = isOnCooldown;
		this.action = action;
		setTooltip(Tooltip.create(getMessage()));
	}

	@Override
	public void onPress() {
		if (canStash()) {
			action.run();
		}
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		return hasCarriedItem.getAsBoolean() && super.isMouseOver(mouseX, mouseY);
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		ResourceLocation texture = isHovered() && canStash() ? HOVER_TEXTURE : NORMAL_TEXTURE;
		graphics.blit(texture, getX(), getY(), 0, 0, SIZE, SIZE, SIZE, SIZE);
		if (isOnCooldown.getAsBoolean()) {
			graphics.fill(getX(), getY(), getX() + SIZE, getY() + SIZE, 0xB0602020);
		}
	}

	private boolean canStash() {
		return hasCarriedItem.getAsBoolean() && !isOnCooldown.getAsBoolean();
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
