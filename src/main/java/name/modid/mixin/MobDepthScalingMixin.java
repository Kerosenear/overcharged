package name.modid.mixin;

import name.modid.HostileMobDepthConfig;
import name.modid.DepthScaledMob;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public class MobDepthScalingMixin implements DepthScaledMob {
	@Unique
	private static final String OVERCHARGED_EXPERIENCE_MULTIPLIER = "overcharged.depth_experience_multiplier";
	@Unique
	private double overcharged$experienceMultiplier = 1.0D;
	@Inject(method = "finalizeSpawn", at = @At("TAIL"))
	private void applyDepthScaling(
		ServerLevelAccessor level,
		DifficultyInstance difficulty,
		MobSpawnType spawnType,
		SpawnGroupData spawnGroupData,
		CallbackInfoReturnable<SpawnGroupData> callbackInfo
	) {
		HostileMobDepthConfig.apply((Mob) (Object) this);
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveExperienceMultiplier(CompoundTag tag, CallbackInfo callbackInfo) {
		tag.putDouble(OVERCHARGED_EXPERIENCE_MULTIPLIER, overcharged$experienceMultiplier);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadExperienceMultiplier(CompoundTag tag, CallbackInfo callbackInfo) {
		if (tag.contains(OVERCHARGED_EXPERIENCE_MULTIPLIER)) {
			overcharged$experienceMultiplier = tag.getDouble(OVERCHARGED_EXPERIENCE_MULTIPLIER);
		}
	}

	@Override
	public double overcharged$getExperienceMultiplier() {
		return overcharged$experienceMultiplier;
	}

	@Override
	public void overcharged$setExperienceMultiplier(double multiplier) {
		overcharged$experienceMultiplier = multiplier;
	}
}
