package name.modid.mixin;

import name.modid.PoisonManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Arrow.class)
public class ArrowPoisonMixin {
	@Inject(method = "doPostHurtEffects", at = @At("HEAD"))
	private void setPoisonSource(LivingEntity target, CallbackInfo callbackInfo) {
		PoisonManager.beginSource(PoisonManager.sourceKeyForWeapon(((Arrow) (Object) this).getWeaponItem()));
	}

	@Inject(method = "doPostHurtEffects", at = @At("RETURN"))
	private void clearPoisonSource(LivingEntity target, CallbackInfo callbackInfo) {
		PoisonManager.endSource();
	}
}
