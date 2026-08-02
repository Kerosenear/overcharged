package name.modid.mixin;

import name.modid.WitchTrader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.raid.Raider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Raider.class)
public class RaiderWitchTraderPersistenceMixin {
	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveWitchTradingState(CompoundTag tag, CallbackInfo callbackInfo) {
		if ((Object) this instanceof WitchTrader trader) {
			tag.putBoolean("OverchargedWitchTrader", trader.overcharged$isTradingUnlocked());
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadWitchTradingState(CompoundTag tag, CallbackInfo callbackInfo) {
		if ((Object) this instanceof WitchTrader trader && tag.getBoolean("OverchargedWitchTrader")) {
			trader.overcharged$setTradingUnlocked(true);
			((Raider) (Object) this).setPersistenceRequired();
		}
	}
}
