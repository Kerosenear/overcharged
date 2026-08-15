package name.modid.mixin;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderMan.class)
public class EnderManNightAggressionMixin {
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void targetNearbyPlayersAtNight(CallbackInfo callbackInfo) {
		EnderMan enderman = (EnderMan) (Object) this;
		if (enderman.level().isClientSide
			|| enderman.level().dimension() != Level.OVERWORLD
			|| !enderman.level().isNight()
			|| enderman.getTarget() != null) {
			return;
		}

		double range = enderman.getAttributeValue(Attributes.FOLLOW_RANGE);
		Player player = enderman.level().getNearestPlayer(TargetingConditions.forCombat().range(range), enderman);
		if (player != null) {
			enderman.setTarget(player);
		}
	}
}
