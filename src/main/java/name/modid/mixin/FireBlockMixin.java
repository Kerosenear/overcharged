package name.modid.mixin;

import name.modid.FlintFireTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FireBlock.class)
public class FireBlockMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void keepFlintFireAlive(
		BlockState state,
		ServerLevel level,
		BlockPos pos,
		RandomSource random,
		CallbackInfo callbackInfo
	) {
		if (FlintFireTracker.isProtected(level, pos)) {
			level.scheduleTick(pos, state.getBlock(), 30);
			callbackInfo.cancel();
		}
	}
}
