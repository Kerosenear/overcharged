package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class ChorusFruitDamageInterruptMixin {
	@Inject(method = "hurt", at = @At("RETURN"))
	private void interruptOvervorldChorusEating(
		DamageSource damageSource,
		float amount,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		LivingEntity entity = (LivingEntity) (Object) this;
		if (callbackInfo.getReturnValue() && entity.isUsingItem()
			&& entity.getUseItem().is(Overcharged.OVERVORLD_CHORUS_FRUIT)) {
			entity.stopUsingItem();
		}
	}
}
