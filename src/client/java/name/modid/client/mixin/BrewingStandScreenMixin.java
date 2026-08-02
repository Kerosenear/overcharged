package name.modid.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.BrewingStandMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewingStandScreen.class)
public class BrewingStandScreenMixin {
	private static final String BASIC_STAND_TITLE = "container.overcharged.basic_brewing_stand";

	@Redirect(
		method = "renderBg",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/BrewingStandMenu;getFuel()I"
		)
	)
	private int showSingleBasicFuelSession(BrewingStandMenu menu) {
		int fuel = menu.getFuel();
		return overcharged$isBasicStand() && (fuel > 0 || menu.getBrewingTicks() > 0) ? 20 : fuel;
	}

	@Inject(
		method = "renderBg",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V",
			ordinal = 0,
			shift = At.Shift.BEFORE
		)
	)
	private void tintBasicFuelIndicator(
		GuiGraphics graphics,
		float partialTick,
		int mouseX,
		int mouseY,
		CallbackInfo callbackInfo
	) {
		if (overcharged$isBasicStand()) {
			graphics.setColor(1.0F, 0.2F, 0.2F, 1.0F);
		}
	}

	@Inject(
		method = "renderBg",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V",
			ordinal = 0,
			shift = At.Shift.AFTER
		)
	)
	private void resetFuelIndicatorColor(
		GuiGraphics graphics,
		float partialTick,
		int mouseX,
		int mouseY,
		CallbackInfo callbackInfo
	) {
		graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private boolean overcharged$isBasicStand() {
		BrewingStandScreen screen = (BrewingStandScreen) (Object) this;
		return screen.getTitle().getString().equals(Component.translatable(BASIC_STAND_TITLE).getString());
	}
}
