package name.modid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public class ObsidianBlockStateMixin {
	@Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
	private void makeObsidianUnbreakable(BlockGetter level, BlockPos position, CallbackInfoReturnable<Float> callbackInfo) {
		BlockState state = (BlockState) (Object) this;
		if (state.is(Blocks.OBSIDIAN)
			|| state.is(Blocks.CRYING_OBSIDIAN)
			|| state.is(Blocks.DRIPSTONE_BLOCK)
			|| state.is(Blocks.POINTED_DRIPSTONE)) {
			callbackInfo.setReturnValue(-1.0F);
		}
		if (state.is(Blocks.ENDER_CHEST)) {
			callbackInfo.setReturnValue(2.5F);
		}
	}

	@Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
	private void makeEnderChestBreakLikeWood(
		Player player,
		BlockGetter level,
		BlockPos position,
		CallbackInfoReturnable<Float> callbackInfo
	) {
		BlockState state = (BlockState) (Object) this;
		if (state.is(Blocks.ENDER_CHEST)) {
			float speed = player.getMainHandItem().getItem() instanceof AxeItem ? player.getDestroySpeed(state) : 1.0F;
			callbackInfo.setReturnValue(speed / 75.0F);
		}
	}

	@Inject(method = "isRandomlyTicking", at = @At("HEAD"), cancellable = true)
	private void enableCryingObsidianGrowthTicks(CallbackInfoReturnable<Boolean> callbackInfo) {
		BlockState state = (BlockState) (Object) this;
		if (state.is(Blocks.CRYING_OBSIDIAN) || state.is(BlockTags.FLOWERS)) {
			callbackInfo.setReturnValue(true);
		}
	}
}
