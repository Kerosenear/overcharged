package name.modid.mixin;

import name.modid.MegaLightningRod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningRodBlock.class)
public class LightningRodBlockMixin {
	@Inject(method = "onLightningStrike", at = @At("TAIL"))
	private void activateMegaRodAfterRealStrike(BlockState state, Level level, BlockPos pos, CallbackInfo callbackInfo) {
		if (level instanceof ServerLevel serverLevel) {
			MegaLightningRod.onLightningRodStruck(serverLevel, pos);
		}
	}
}
