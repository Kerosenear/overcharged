package name.modid.mixin;

import name.modid.PlayerValuables;
import name.modid.ValuableStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MerchantMenu.class)
public class MerchantMenuValuablesMixin {
	@Shadow @Final private Merchant trader;

	@Inject(method = "moveFromInventoryToPaymentSlot", at = @At("HEAD"), cancellable = true)
	private void useValuableBalance(int paymentSlot, ItemCost cost, CallbackInfo callbackInfo) {
		Player player = trader.getTradingPlayer();
		if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.isCreative()) {
			return;
		}
		ItemStack required = cost.itemStack();
		int valuableSlot = ValuableStorage.slotFor(required);
		if (valuableSlot < 0 || ((PlayerValuables) serverPlayer).overcharged$getValuableCount(valuableSlot) < required.getCount()) {
			return;
		}
		((MerchantMenu) (Object) this).getSlot(paymentSlot).set(ValuableStorage.createTradeCredit(required));
		callbackInfo.cancel();
	}

	@Inject(method = "tryMoveItems", at = @At("HEAD"))
	private void clearTradeCreditsBeforeSelectingOffer(int selection, CallbackInfo callbackInfo) {
		clearTradeCredits();
	}

	@Inject(method = "removed", at = @At("HEAD"))
	private void clearTradeCreditsOnClose(Player player, CallbackInfo callbackInfo) {
		clearTradeCredits();
	}

	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void preventTakingTradeCredit(Player player, int slot, CallbackInfoReturnable<ItemStack> callbackInfo) {
		if (slot >= 0 && slot <= 1 && ValuableStorage.isTradeCredit(((MerchantMenu) (Object) this).getSlot(slot).getItem())) {
			callbackInfo.setReturnValue(ItemStack.EMPTY);
		}
	}

	private void clearTradeCredits() {
		MerchantMenu menu = (MerchantMenu) (Object) this;
		for (int slot = 0; slot < 2; slot++) {
			Slot paymentSlot = menu.getSlot(slot);
			if (ValuableStorage.isTradeCredit(paymentSlot.getItem())) {
				paymentSlot.set(ItemStack.EMPTY);
			}
		}
	}
}
