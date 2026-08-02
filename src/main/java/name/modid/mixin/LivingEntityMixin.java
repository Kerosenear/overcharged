package name.modid.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	@ModifyVariable(
		method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
		at = @At("HEAD"),
		argsOnly = true
	)
	private MobEffectInstance makeIronGolemEffectInfinite(MobEffectInstance effect) {
		if (!((Object) this instanceof IronGolem)) {
			return effect;
		}
		return new MobEffectInstance(
			effect.getEffect(),
			MobEffectInstance.INFINITE_DURATION,
			effect.getAmplifier(),
			effect.isAmbient(),
			effect.isVisible(),
			effect.showIcon()
		);
	}

	@Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
	private void allowAllIronGolemEffects(
		MobEffectInstance effect,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if ((Object) this instanceof IronGolem) {
			callbackInfo.setReturnValue(true);
		}
	}

	@Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
	private void disableTotemProtection(DamageSource damageSource, CallbackInfoReturnable<Boolean> callbackInfo) {
		callbackInfo.setReturnValue(false);
	}
}
