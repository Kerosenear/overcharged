package name.modid.mixin;

import name.modid.EclogiteWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ProtoChunk.class)
public class ProtoChunkMixin {
	@ModifyVariable(method = "setBlockState", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private BlockState replaceLowerDeepslateWithEclogite(BlockState state, BlockPos position, BlockState ignoredState, boolean moved) {
		if (EclogiteWorldgen.isPlacingStructure()) {
			return state;
		}
		return EclogiteWorldgen.replaceTerrain(state, position);
	}
}
