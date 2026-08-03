package name.modid.mixin;

import name.modid.EndPortalManager;
import name.modid.EnderChestStorage;
import name.modid.VanillaPortalTeleports;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public class LevelChunkMixin {
	@Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
	private void preventPoweredRailPlacement(
		BlockPos position,
		BlockState newState,
		boolean moved,
		CallbackInfoReturnable<BlockState> callbackInfo
	) {
		if (newState.is(Blocks.POWERED_RAIL)) {
			callbackInfo.setReturnValue(null);
		}
	}

	@Inject(method = "setBlockState", at = @At("RETURN"))
	private void updateCustomEndPortal(BlockPos position, BlockState newState, boolean moved, CallbackInfoReturnable<BlockState> callbackInfo) {
		BlockState oldState = callbackInfo.getReturnValue();
		if (oldState == null || oldState.equals(newState)) {
			return;
		}

		LevelChunk chunk = (LevelChunk) (Object) this;
		if (chunk.getLevel() instanceof ServerLevel level) {
			EndPortalManager.onBlockChanged(level, position, oldState, newState);
			VanillaPortalTeleports.onBlockChanged(level, position, oldState, newState);
			EnderChestStorage.onBlockChanged(level, position, oldState.is(Blocks.ENDER_CHEST), newState.is(Blocks.ENDER_CHEST));
		}
	}
}
