package name.modid.mixin;

import name.modid.PlayerValuables;
import name.modid.ValuableStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantResultSlot.class)
public class MerchantResultSlotValuablesMixin {
	@Shadow @Final private MerchantContainer slots;

	@Inject(method = "onTake", at = @At("HEAD"))
	private void spendTradeCredits(Player player, ItemStack result, CallbackInfo callbackInfo) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		PlayerValuables valuables = (PlayerValuables) serverPlayer;
		for (int paymentSlot = 0; paymentSlot < 2; paymentSlot++) {
			ItemStack credit = slots.getItem(paymentSlot);
			if (!ValuableStorage.isTradeCredit(credit)) {
				continue;
			}
			int valuableSlot = ValuableStorage.slotFor(credit);
			if (valuableSlot >= 0) {
				valuables.overcharged$removeValuable(valuableSlot, credit.getCount());
			}
		}
	}
}
