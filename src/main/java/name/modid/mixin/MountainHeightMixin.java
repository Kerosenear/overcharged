package name.modid.mixin;

import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseRouterData;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseRouterData.class)
public class MountainHeightMixin {
	@Inject(method = "overworld", at = @At("RETURN"), cancellable = true)
	private static void raiseMountainRidges(
		HolderGetter<DensityFunction> densityFunctions,
		HolderGetter<NormalNoise.NoiseParameters> noiseParameters,
		boolean largeBiomes,
		boolean amplified,
		CallbackInfoReturnable<NoiseRouter> callbackInfo
	) {
		if (largeBiomes || amplified) {
			return;
		}
		NoiseRouter router = callbackInfo.getReturnValue();
		DensityFunction mountainLift = DensityFunctions.rangeChoice(
			router.ridges(), 0.55D, 2.0D, DensityFunctions.zero(), DensityFunctions.constant(0.12D)
		);
		callbackInfo.setReturnValue(new NoiseRouter(
			router.barrierNoise(), router.fluidLevelFloodednessNoise(), router.fluidLevelSpreadNoise(), router.lavaNoise(),
			router.temperature(), router.vegetation(), router.continents(), router.erosion(), router.depth(), router.ridges(),
			router.initialDensityWithoutJaggedness(), DensityFunctions.add(router.finalDensity(), mountainLift),
			router.veinToggle(), router.veinRidged(), router.veinGap()
		));
	}
}
