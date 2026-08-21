package name.modid.mixin;

import name.modid.AdrenalineEnchantment;
import name.modid.FallenKingEnchantment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public class FallenKingDamageMixin {
	@ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float addFallenKingDamage(float amount, DamageSource damageSource) {
		return damageSource.is(DamageTypes.PLAYER_ATTACK) && damageSource.getEntity() instanceof ServerPlayer player
			? amount + FallenKingEnchantment.damageBonus(player) + AdrenalineEnchantment.damageBonus(player)
			: amount;
	}
}
