package name.modid.client.mixin;

import name.modid.CopycatMarkers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LevelRenderer.class)
public class CopycatBreakSoundMixin {
	@Redirect(
		method = "levelEvent",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getSoundType()Lnet/minecraft/world/level/block/SoundType;")
	)
	private SoundType useDirtBreakSound(BlockState state, int eventId, BlockPos position, int data) {
		return eventId == 2001 && CopycatMarkers.isCopycat(Minecraft.getInstance().level, position)
			? Blocks.DIRT.defaultBlockState().getSoundType()
			: state.getSoundType();
	}
}
