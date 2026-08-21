package name.modid.mixin;

import name.modid.ValuableStorage;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slot.class)
public class SlotValuableCreditMixin {
	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void preventPickingUpTradeCredit(Player player, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (ValuableStorage.isTradeCredit(((Slot) (Object) this).getItem())) {
			callbackInfo.setReturnValue(false);
		}
	}
}
