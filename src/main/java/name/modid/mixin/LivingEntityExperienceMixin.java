package name.modid.mixin;

import name.modid.DepthScaledMob;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityExperienceMixin {
	@Inject(method = "getExperienceReward", at = @At("RETURN"), cancellable = true)
	private void scaleDepthMobExperience(
		ServerLevel level,
		Entity entity,
		CallbackInfoReturnable<Integer> callbackInfo
	) {
		if ((Object) this instanceof DepthScaledMob scaledMob) {
			callbackInfo.setReturnValue((int) Math.round(
				callbackInfo.getReturnValue() * scaledMob.overcharged$getExperienceMultiplier()
			));
		}
	}
}
