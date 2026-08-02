package name.modid.mixin;

import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SnowGolem.class)
public class SnowGolemAggressionMixin {
	@Inject(method = "registerGoals", at = @At("TAIL"))
	private void targetPlayers(CallbackInfo callbackInfo) {
		((MobTargetSelectorAccessor) this).overcharged$getTargetSelector()
			.addGoal(1, new NearestAttackableTargetGoal<>((SnowGolem) (Object) this, Player.class, true));
	}
}
