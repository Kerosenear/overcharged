package name.modid.client.mixin;

import name.modid.client.EnchantmentScreenScrollAccess;
import name.modid.client.EnchantingScreenUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ContainerEventHandler.class)
public interface EnchantmentScreenScrollMixin {
	@Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
	private void scrollEnchantingLists(double mouseX, double mouseY, double horizontalAmount, double verticalAmount, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (!((Object) this instanceof EnchantmentScreen screen)
			|| !((Object) this instanceof EnchantmentScreenScrollAccess scrollAccess)
			|| verticalAmount == 0.0) {
			return;
		}
		AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) (Object) this;
		int left = accessor.overcharged$getLeftPos();
		int top = accessor.overcharged$getTopPos();
		int direction = verticalAmount > 0.0 ? -1 : 1;
		if (EnchantingScreenUi.isInside(mouseX, mouseY, left + 60, top + 14, 107, 57)) {
			scrollAccess.overcharged$setOptionsScroll(Math.max(0, scrollAccess.overcharged$getOptionsScroll() + direction));
			callbackInfo.setReturnValue(true);
		}
	}
}
