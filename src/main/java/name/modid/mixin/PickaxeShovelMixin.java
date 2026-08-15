package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives every vanilla pickaxe the two shovel functions that remain in the game. */
@Mixin(Item.class)
public class PickaxeShovelMixin {
	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void mineShovelBlocksAtPickaxeSpeed(
		ItemStack stack,
		BlockState state,
		CallbackInfoReturnable<Float> callbackInfo
	) {
		Item item = (Item) (Object) this;
		if (item instanceof PickaxeItem pickaxe && state.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
			callbackInfo.setReturnValue(((TieredItem) pickaxe).getTier().getSpeed());
		}
	}

	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void flattenGroundWithPickaxe(UseOnContext context, CallbackInfoReturnable<InteractionResult> callbackInfo) {
		if (!((Object) this instanceof PickaxeItem) || context.getClickedFace().getAxis().isVertical() && context.getClickedFace().getStepY() < 0) {
			return;
		}

		Level level = context.getLevel();
		BlockPos position = context.getClickedPos();
		BlockState state = level.getBlockState(position);
		if (!canFlatten(state) || !level.getBlockState(position.above()).isAir()) {
			return;
		}

		Player player = context.getPlayer();
		BlockState path = Blocks.DIRT_PATH.defaultBlockState();
		level.playSound(player, position, SoundEvents.SHOVEL_FLATTEN, SoundSource.BLOCKS, 1.0F, 1.0F);
		if (!level.isClientSide) {
			level.setBlock(position, path, 11);
			level.gameEvent(GameEvent.BLOCK_CHANGE, position, GameEvent.Context.of(player, path));
			if (player != null) {
				context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
			}
		}
		callbackInfo.setReturnValue(InteractionResult.sidedSuccess(level.isClientSide));
	}

	private static boolean canFlatten(BlockState state) {
		return state.is(Blocks.GRASS_BLOCK)
			|| state.is(Blocks.DIRT)
			|| state.is(Blocks.PODZOL)
			|| state.is(Blocks.COARSE_DIRT)
			|| state.is(Blocks.MYCELIUM)
			|| state.is(Blocks.ROOTED_DIRT);
	}
}
