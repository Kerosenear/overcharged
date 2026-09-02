package name.modid.client.mixin;

import name.modid.client.clouds.OverchargedClouds;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Options.class)
public abstract class CloudDistanceOptionsMixin {
	@Inject(method = "getCloudsType", at = @At("RETURN"), cancellable = true)
	private void keepDistantClouds(CallbackInfoReturnable<CloudStatus> callback) {
		if (callback.getReturnValue() == CloudStatus.OFF && OverchargedClouds.ignoresTerrainDistance()) {
			// Read the user's setting, including OFF; only remove the implicit terrain-distance cutoff.
			callback.setReturnValue(((Options) (Object) this).cloudStatus().get());
		}
	}
}
