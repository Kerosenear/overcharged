package name.modid.mixin;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseBasedChunkGenerator.class)
public class NoiseBasedChunkGeneratorMixin {
	private static final int VANILLA_LAVA_LEVEL = -54;

	@Inject(method = "createFluidPicker", at = @At("RETURN"), cancellable = true)
	private static void removeOverworldLavaLevel(NoiseGeneratorSettings settings, CallbackInfoReturnable<Aquifer.FluidPicker> callbackInfo) {
		if (!settings.defaultFluid().is(Blocks.WATER)) {
			return;
		}

		Aquifer.FluidPicker vanillaPicker = callbackInfo.getReturnValue();
		Aquifer.FluidStatus dryBottom = new Aquifer.FluidStatus(VANILLA_LAVA_LEVEL, Blocks.AIR.defaultBlockState());
		callbackInfo.setReturnValue((x, y, z) -> {
			Aquifer.FluidStatus status = vanillaPicker.computeFluid(x, y, z);
			return status.at(y).is(Blocks.LAVA) ? dryBottom : status;
		});
	}
}
