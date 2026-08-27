package name.modid.mixin;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.SpringFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SpringConfiguration;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents vanilla's isolated lava springs from cutting through Nether islands. */
@Mixin(SpringFeature.class)
public class SpringFeatureMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void preventNetherLavaSprings(
		FeaturePlaceContext<SpringConfiguration> context,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if (context.level().getLevel().dimension() == Level.NETHER
			&& context.config().state.is(Fluids.LAVA)) {
			callbackInfo.setReturnValue(false);
		}
	}
}
