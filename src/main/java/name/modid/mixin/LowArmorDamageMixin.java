package name.modid.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import name.modid.Overcharged;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public class LowArmorDamageMixin {
	@ModifyExpressionValue(
		method = "actuallyHurt",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"
		)
	)
	private float increaseLowArmorDamage(float damage, DamageSource damageSource) {
		if (damageSource.is(DamageTypeTags.IS_FALL)) {
			return damage;
		}
		Player player = (Player) (Object) this;
		MobEffectInstance lowArmor = player.getEffect(Overcharged.LOW_ARMOR_EFFECT);
		if (lowArmor == null) {
			return damage;
		}

        float multiplier = switch (lowArmor.getAmplifier()) {
            case 0 -> 1.40F;
            case 1 -> 1.70F;
            default -> 2.1F;
        };

        return damage * multiplier;
	}
}
