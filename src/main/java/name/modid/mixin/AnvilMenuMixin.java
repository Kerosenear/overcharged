package name.modid.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AnvilMenu.class)
public class AnvilMenuMixin {
	@Shadow @Final private DataSlot cost;

	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void allowFreeAnvilPickup(Player player, boolean hasStack, CallbackInfoReturnable<Boolean> callbackInfo) {
		callbackInfo.setReturnValue(true);
	}

	@Inject(method = "createResult", at = @At("TAIL"))
	private void removeVanillaLevelCost(org.spongepowered.asm.mixin.injection.callback.CallbackInfo callbackInfo) {
		cost.set(0);
	}
}
