package name.modid.mixin;

import name.modid.PoisonManager;
import name.modid.Overcharged;
import name.modid.WindPotionEffects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownPotion.class)
public class ThrownPotionMixin {
	@Inject(method = "onHit", at = @At("HEAD"))
	private void burstWindPotion(HitResult hitResult, CallbackInfo callbackInfo) {
		ThrownPotion potion = (ThrownPotion) (Object) this;
		PotionContents contents = potion.getItem().get(DataComponents.POTION_CONTENTS);
		if (contents != null && contents.is(Overcharged.POTION_OF_WIND)) {
			WindPotionEffects.burst(potion.level(), hitResult.getLocation());
		}
	}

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
