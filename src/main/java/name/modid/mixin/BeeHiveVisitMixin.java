package name.modid.mixin;

import name.modid.HiveVisitTrackedBee;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.animal.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Bee.class)
public class BeeHiveVisitMixin implements HiveVisitTrackedBee {
	@Unique
	private static final String OVERCHARGED_TICKS_SINCE_HIVE_VISIT = "OverchargedTicksSinceHiveVisit";
	@Unique
	private static final int MAX_TICKS_WITHOUT_HIVE = 20 * 60 * 20;
	@Unique
	private int overcharged$ticksSinceHiveVisit;

	@Override
	public void overcharged$resetHiveVisitTimer() {
		overcharged$ticksSinceHiveVisit = 0;
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void dieWithoutHiveVisit(CallbackInfo callbackInfo) {
		Bee bee = (Bee) (Object) this;
		if (!bee.level().isClientSide() && bee.isAlive() && ++overcharged$ticksSinceHiveVisit >= MAX_TICKS_WITHOUT_HIVE) {
			bee.hurt(bee.damageSources().starve(), Float.MAX_VALUE);
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveHiveVisitTimer(CompoundTag tag, CallbackInfo callbackInfo) {
		tag.putInt(OVERCHARGED_TICKS_SINCE_HIVE_VISIT, overcharged$ticksSinceHiveVisit);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadHiveVisitTimer(CompoundTag tag, CallbackInfo callbackInfo) {
		overcharged$ticksSinceHiveVisit = tag.getInt(OVERCHARGED_TICKS_SINCE_HIVE_VISIT);
	}
}
