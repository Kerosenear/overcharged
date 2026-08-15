package name.modid.mixin;

import name.modid.PoisonManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownPotion.class)
public class ThrownPotionMixin {
	@Inject(method = "applySplash", at = @At("HEAD"))
	private void setPoisonSource(Iterable<?> effects, Entity directHit, CallbackInfo callbackInfo) {
		ThrownPotion potion = (ThrownPotion) (Object) this;
		PoisonManager.beginSource(BuiltInRegistries.ITEM.getKey(potion.getItem().getItem()).toString());
	}

	@Inject(method = "applySplash", at = @At("RETURN"))
	private void clearPoisonSource(Iterable<?> effects, Entity directHit, CallbackInfo callbackInfo) {
		PoisonManager.endSource();
	}
}
