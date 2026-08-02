package name.modid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MagmaBlock.class)
public class MagmaBlockMixin {
	@Inject(method = "updateShape", at = @At("HEAD"), cancellable = true)
	private void convertWhenLavaSpreadsNearby(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos position, BlockPos neighborPosition, CallbackInfoReturnable<BlockState> callbackInfo) {
		if (neighborState.getFluidState().is(FluidTags.LAVA)) {
			playConversionSound(level, position);
			callbackInfo.setReturnValue(Blocks.LAVA.defaultBlockState());
		}
	}

	@Inject(method = "onPlace", at = @At("TAIL"))
	private void convertWhenPlacedNearLava(BlockState state, Level level, BlockPos position, BlockState oldState, boolean movedByPiston, CallbackInfo callbackInfo) {
		if (!level.isClientSide && hasAdjacentLava(level, position)) {
			playConversionSound(level, position);
			level.setBlockAndUpdate(position, Blocks.LAVA.defaultBlockState());
		}
	}

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void convertOnScheduledTick(BlockState state, ServerLevel level, BlockPos position, RandomSource random, CallbackInfo callbackInfo) {
		if (hasAdjacentLava(level, position)) {
			playConversionSound(level, position);
			level.setBlockAndUpdate(position, Blocks.LAVA.defaultBlockState());
			callbackInfo.cancel();
		}
	}

	private static void playConversionSound(LevelAccessor level, BlockPos position) {
		RandomSource random = level.getRandom();
		level.playSound(
			null,
			position,
			SoundEvents.LAVA_EXTINGUISH,
			SoundSource.BLOCKS,
			0.5F,
			2.6F + (random.nextFloat() - random.nextFloat()) * 0.8F
		);
	}

	private static boolean hasAdjacentLava(BlockGetter level, BlockPos position) {
		for (Direction direction : Direction.values()) {
			if (level.getFluidState(position.relative(direction)).is(FluidTags.LAVA)) {
				return true;
			}
		}
		return false;
	}
}
