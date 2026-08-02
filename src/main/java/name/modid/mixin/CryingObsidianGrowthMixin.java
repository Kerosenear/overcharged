package name.modid.mixin;

import name.modid.BeeMeadowSpawner;
import name.modid.RoseOfLapisGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockBehaviour.class)
public class CryingObsidianGrowthMixin {
	@Inject(method = "randomTick", at = @At("HEAD"))
	private void growRoseOfLapis(BlockState state, ServerLevel level, BlockPos position, RandomSource random, CallbackInfo callbackInfo) {
		if (state.is(Blocks.CRYING_OBSIDIAN)) {
			RoseOfLapisGrowth.tryGrow(level, position, random);
		} else if (state.is(BlockTags.FLOWERS)) {
			BeeMeadowSpawner.trySpawn(level, position, random);
		}
	}
}
