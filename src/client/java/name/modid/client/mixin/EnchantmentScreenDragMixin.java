package name.modid.client.mixin;

import name.modid.client.EnchantmentScreenScrollAccess;
import name.modid.client.EnchantingScreenUi;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public class EnchantmentScreenDragMixin {
	@Inject(method = "renderLabels", at = @At("HEAD"), cancellable = true)
	private void hideVanillaEnchantingLabels(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo callbackInfo) {
		if ((Object) this instanceof EnchantmentScreen) {
			callbackInfo.cancel();
		}
	}

	@Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
	private void dragEnchantingScrollbar(double mouseX, double mouseY, int button, double dragX, double dragY, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (!((Object) this instanceof EnchantmentScreen screen)
			|| !((Object) this instanceof EnchantmentScreenScrollAccess scrollAccess)
			|| !scrollAccess.overcharged$isDraggingScrollbar()) {
			return;
		}
		AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) (Object) this;
		EnchantingScreenUi.updateOptionsScroll(screen, mouseY, accessor.overcharged$getTopPos());
		callbackInfo.setReturnValue(true);
	}

	@Inject(method = "mouseReleased", at = @At("HEAD"))
	private void releaseEnchantingScrollbar(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (button == 0 && (Object) this instanceof EnchantmentScreenScrollAccess scrollAccess) {
			scrollAccess.overcharged$setDraggingScrollbar(false);
		}
	}
}
