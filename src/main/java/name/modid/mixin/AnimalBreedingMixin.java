package name.modid.mixin;

import name.modid.BredMob;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Animal.class)
public class AnimalBreedingMixin implements BredMob {
	@Unique
	private static final String OVERCHARGED_BRED_TAG = "OverchargedBred";

	@Unique
	private boolean overcharged$bred;

	@Inject(method = "finalizeSpawnChildFromBreeding", at = @At("HEAD"))
	private void markBreedOffspring(
		ServerLevel level,
		Animal otherParent,
		AgeableMob child,
		CallbackInfo callbackInfo
	) {
		if (child instanceof BredMob bredMob) {
			bredMob.overcharged$setBred(true);
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveBredMarker(CompoundTag tag, CallbackInfo callbackInfo) {
		if (overcharged$bred) {
			tag.putBoolean(OVERCHARGED_BRED_TAG, true);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadBredMarker(CompoundTag tag, CallbackInfo callbackInfo) {
		overcharged$bred = tag.getBoolean(OVERCHARGED_BRED_TAG);
	}

	@Override
	public boolean overcharged$isBred() {
		return overcharged$bred;
	}

	@Override
	public void overcharged$setBred(boolean bred) {
		overcharged$bred = bred;
	}
}
