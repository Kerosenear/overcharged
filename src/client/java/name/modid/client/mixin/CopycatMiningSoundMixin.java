package name.modid.client.mixin;

import name.modid.CopycatMarkers;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MultiPlayerGameMode.class)
public class CopycatMiningSoundMixin {
	@Redirect(
		method = "continueDestroyBlock",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getSoundType()Lnet/minecraft/world/level/block/SoundType;")
	)
	private SoundType useDirtHitSound(BlockState state, BlockPos position, Direction direction) {
		return CopycatMarkers.isCopycat(net.minecraft.client.Minecraft.getInstance().level, position)
			? Blocks.DIRT.defaultBlockState().getSoundType()
			: state.getSoundType();
	}
}
