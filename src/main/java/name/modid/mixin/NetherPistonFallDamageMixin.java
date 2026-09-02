package name.modid.mixin;

import name.modid.NetherPistonFlight;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class NetherPistonFallDamageMixin {
	@Inject(method="hurt",at=@At("HEAD"),cancellable=true)
	private void pistonFallProtection(DamageSource source,float damage,CallbackInfoReturnable<Boolean> cir) {
		var flight = ((NetherPistonFlight.Access)this).overcharged$pistonFlight();
		if (source.is(DamageTypeTags.IS_FALL) && flight.protectedFall()) { flight.clear(); cir.setReturnValue(false); }
	}
}
