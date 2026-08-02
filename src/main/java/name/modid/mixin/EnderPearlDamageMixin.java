package name.modid.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import name.modid.OverchargedPearlTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
public class EnderPearlDamageMixin {
	@ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float doubleEnderPearlDamage(float amount, DamageSource damageSource) {
		Entity entity = (Entity) (Object) this;
		if (entity instanceof Player && OverchargedPearlTracker.isTracked(damageSource.getDirectEntity())) {
			return 0.0F;
		}
		return amount;
	}
}
