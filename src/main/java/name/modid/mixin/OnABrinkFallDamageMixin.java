package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class OnABrinkFallDamageMixin {
	@Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
	private void preventOnABrinkFallDamage(
		DamageSource damageSource,
		float amount,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if ((Object) this instanceof Player player
			&& player.hasEffect(Overcharged.ON_A_BRINK_EFFECT)
			&& damageSource.is(DamageTypeTags.IS_FALL)) {
			callbackInfo.setReturnValue(false);
		}
	}
}
