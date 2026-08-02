package name.modid.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class ServerPlayerExperienceMixin {
	@Inject(method = "restoreFrom", at = @At("TAIL"))
	private void preserveExperienceAfterRespawn(ServerPlayer previousPlayer, boolean keepEverything, CallbackInfo callbackInfo) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		player.experienceLevel = previousPlayer.experienceLevel;
		player.experienceProgress = previousPlayer.experienceProgress;
		player.totalExperience = previousPlayer.totalExperience;
	}
}
