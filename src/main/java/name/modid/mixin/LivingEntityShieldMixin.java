package name.modid.mixin;

import name.modid.BucklerAbility;
import name.modid.AntiMageEnchantment;
import name.modid.ShieldMechanics;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityShieldMixin {
	@Inject(method = "isDamageSourceBlocked", at = @At("HEAD"), cancellable = true)
	private void applyCustomShieldBlocking(DamageSource source, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (!((Object) this instanceof Player player)) {
			return;
		}
		if (player instanceof ServerPlayer serverPlayer && BucklerAbility.isActive(serverPlayer)) {
			boolean antiMage = AntiMageEnchantment.isActive(player);
			if (antiMage ? isNonPhysicalDamage(source) : isPhysicalDamage(source)) {
				callbackInfo.setReturnValue(true);
				return;
			}
		}
		if (source.is(DamageTypeTags.BYPASSES_SHIELD)) {
			return;
		}
		Vec3 sourcePosition = source.getSourcePosition();
		if (sourcePosition == null) {
			return;
		}
		if (ShieldMechanics.isHeavyShieldRaised(player)
			&& ShieldMechanics.blocksHeavyShieldAttack(player, sourcePosition)) {
			callbackInfo.setReturnValue(true);
		}
	}

	private static boolean isPhysicalDamage(DamageSource source) {
		Entity directEntity = source.getDirectEntity();
		return directEntity instanceof AbstractArrow
			|| directEntity instanceof LivingEntity
			|| source.is(DamageTypes.PLAYER_ATTACK)
			|| source.is(DamageTypes.MOB_ATTACK)
			|| source.is(DamageTypes.MOB_ATTACK_NO_AGGRO);
	}

	private static boolean isNonPhysicalDamage(DamageSource source) {
		Entity directEntity = source.getDirectEntity();
		return !isPhysicalDamage(source)
			|| source.is(DamageTypeTags.IS_FIRE)
			|| source.is(DamageTypes.MAGIC)
			|| source.is(DamageTypes.INDIRECT_MAGIC)
			|| source.is(DamageTypes.WITHER)
			|| directEntity instanceof ThrownPotion;
	}
}
