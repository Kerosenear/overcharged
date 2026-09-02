package name.modid.mixin;

import name.modid.DisabledTools;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.entity.npc.AbstractVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractVillager.class)
public class AbstractVillagerMixin {
	@Inject(method = "getOffers", at = @At("RETURN"))
	private void removeDisabledToolTrades(CallbackInfoReturnable<MerchantOffers> callbackInfo) {
		callbackInfo.getReturnValue().removeIf(offer -> DisabledTools.isShovel(offer.getResult())
			|| DisabledTools.isNonIronHoe(offer.getResult()));
	}
}
