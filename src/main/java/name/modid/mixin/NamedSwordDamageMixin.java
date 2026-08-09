package name.modid.mixin;

import name.modid.NamedItemEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public class NamedSwordDamageMixin {
	@ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float modifyEnderSlayerDamage(float amount, DamageSource damageSource) {
		if (!(damageSource.getEntity() instanceof Player player) || !NamedItemEffects.isEnderSlayer(player.getMainHandItem())) {
			return amount;
		}
		LivingEntity target = (LivingEntity) (Object) this;
		if (target instanceof EnderMan || target instanceof Endermite) {
			return amount + 3.0F;
		}
		return target instanceof Mob ? Math.max(0.0F, amount - 1.0F) : amount;
	}
}
