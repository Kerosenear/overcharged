package name.modid.mixin;

import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.GeodeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.GeodeConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GeodeFeature.class)
public class GeodeFeatureMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void preventLowerEclogiteGeodes(
		FeaturePlaceContext<GeodeConfiguration> context,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if (context.origin().getY() <= -24) {
			callbackInfo.setReturnValue(false);
		}
	}
}
