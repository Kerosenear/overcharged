package name.modid.mixin;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerExperienceMixin {
	@Inject(method = "getXpNeededForNextLevel", at = @At("HEAD"), cancellable = true)
	private void useFixedExperiencePerLevel(CallbackInfoReturnable<Integer> callbackInfo) {
		callbackInfo.setReturnValue(80);
	}

	@Inject(method = "giveExperienceLevels", at = @At("HEAD"), cancellable = true)
	private void preventLevelLoss(int levels, CallbackInfo callbackInfo) {
		if (levels < 0) {
			callbackInfo.cancel();
		}
	}

	@Inject(method = "giveExperiencePoints", at = @At("HEAD"), cancellable = true)
	private void preventExperiencePointLoss(int points, CallbackInfo callbackInfo) {
		if (points < 0) {
			callbackInfo.cancel();
		}
	}

	@ModifyVariable(method = "onEnchantmentPerformed", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int preventEnchantingLevelCost(int levelCost) {
		return 0;
	}
}
