package name.modid.mixin;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.level.levelgen.Aquifer$NoiseBasedAquifer")
public class NoiseBasedAquiferMixin {
	@Shadow
	@Final
	private Aquifer.FluidPicker globalFluidPicker;

	@Inject(method = "computeFluidType", at = @At("RETURN"), cancellable = true)
	private void removeOverworldLavaNoise(int x, int y, int z, Aquifer.FluidStatus globalStatus, int fluidLevel, CallbackInfoReturnable<BlockState> callbackInfo) {
		if (callbackInfo.getReturnValue().is(Blocks.LAVA)
			&& !globalFluidPicker.computeFluid(x, y, z).at(y).is(Blocks.LAVA)) {
			callbackInfo.setReturnValue(Blocks.AIR.defaultBlockState());
		}
	}
}
