package name.modid.mixin;

import name.modid.PoisonManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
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
		if (effect.is(net.minecraft.world.effect.MobEffects.POISON)) {
			return PoisonManager.normalizeDuration(effect);
		}
		if (!((Object) this instanceof IronGolem) || effect.is(net.minecraft.world.effect.MobEffects.POISON)) {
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
		if ((Object) this instanceof IronGolem || effect.is(net.minecraft.world.effect.MobEffects.POISON)) {
			callbackInfo.setReturnValue(true);
		}
	}

	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"))
	private void trackPoisonSource(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> callbackInfo) {
		PoisonManager.apply((LivingEntity) (Object) this, effect, source);
	}

	@Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
	private void disableTotemProtection(DamageSource damageSource, CallbackInfoReturnable<Boolean> callbackInfo) {
		callbackInfo.setReturnValue(false);
	}

	@Inject(method = "hurt", at = @At("RETURN"))
	private void halvePlayerDamageInvulnerability(
		DamageSource damageSource,
		float damage,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if (callbackInfo.getReturnValue() && (Object) this instanceof Player player) {
			player.invulnerableTime = Math.min(player.invulnerableTime, 10);
		}
	}
}
