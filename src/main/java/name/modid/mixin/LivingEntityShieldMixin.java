package name.modid.mixin;

import name.modid.BucklerAbility;
import name.modid.ShieldMechanics;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityShieldMixin {
	@Inject(method = "isDamageSourceBlocked", at = @At("HEAD"), cancellable = true)
	private void applyCustomShieldBlocking(DamageSource source, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (!((Object) this instanceof Player player) || source.is(DamageTypeTags.BYPASSES_SHIELD)) {
			return;
		}
		Vec3 sourcePosition = source.getSourcePosition();
		if (sourcePosition == null) {
			return;
		}
		if (player instanceof ServerPlayer serverPlayer && BucklerAbility.isActive(serverPlayer)) {
			callbackInfo.setReturnValue(true);
			return;
		}
		if (ShieldMechanics.isHeavyShieldRaised(player)
			&& ShieldMechanics.blocksHeavyShieldAttack(player, sourcePosition)) {
			callbackInfo.setReturnValue(true);
		}
	}
}
