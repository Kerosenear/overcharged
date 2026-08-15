package name.modid.mixin;

import name.modid.FueledFurnace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public class FueledFurnacePlacementMixin {
	@Unique
	private static final ThreadLocal<Boolean> OVERCHARGED_FUELED_FURNACE_PLACEMENT = ThreadLocal.withInitial(() -> false);

	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void fillFurnaceFromLava(UseOnContext context, CallbackInfoReturnable<InteractionResult> callbackInfo) {
		if (overcharged$fillFromLava(context)) {
			callbackInfo.setReturnValue(InteractionResult.sidedSuccess(context.getLevel().isClientSide));
		}
	}

	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void fillFurnaceBeforePlacement(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> callbackInfo) {
		if (overcharged$fillFromLava(context)) {
			callbackInfo.setReturnValue(InteractionResult.sidedSuccess(context.getLevel().isClientSide));
		}
	}

	@Inject(method = "place", at = @At("HEAD"))
	private void rememberFueledFurnace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> callbackInfo) {
		BlockItem item = (BlockItem) (Object) this;
		OVERCHARGED_FUELED_FURNACE_PLACEMENT.set(item.getBlock() == Blocks.FURNACE && FueledFurnace.isFueled(context.getItemInHand()));
	}

	@Inject(method = "place", at = @At("RETURN"))
	private void transferFuelToPlacedFurnace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> callbackInfo) {
		boolean fueledPlacement = OVERCHARGED_FUELED_FURNACE_PLACEMENT.get();
		OVERCHARGED_FUELED_FURNACE_PLACEMENT.remove();
		if (!fueledPlacement || !callbackInfo.getReturnValue().consumesAction() || context.getLevel().isClientSide) {
			return;
		}

		BlockPos position = context.getClickedPos();
		BlockEntity blockEntity = context.getLevel().getBlockEntity(position);
		if (!(blockEntity instanceof AbstractFurnaceBlockEntity furnace)) {
			return;
		}

		AbstractFurnaceBlockEntityAccessor accessor = (AbstractFurnaceBlockEntityAccessor) furnace;
		accessor.overcharged$setLitTime(FueledFurnace.LAVA_BURN_TICKS);
		accessor.overcharged$setLitDuration(FueledFurnace.LAVA_BURN_TICKS);
		BlockState state = context.getLevel().getBlockState(position);
		if (state.hasProperty(AbstractFurnaceBlock.LIT)) {
			context.getLevel().setBlock(position, state.setValue(AbstractFurnaceBlock.LIT, true), 2);
		}
		furnace.setChanged();
	}

	@Unique
	private boolean overcharged$fillFromLava(UseOnContext context) {
		BlockItem item = (BlockItem) (Object) this;
		Player player = context.getPlayer();
		if (item.getBlock() != Blocks.FURNACE || player == null || !player.isShiftKeyDown()) {
			return false;
		}

		BlockPos lavaPosition = overcharged$findLavaSource(context);
		if (lavaPosition == null) {
			return false;
		}

		if (!context.getLevel().isClientSide) {
			ItemStack heldFurnaces = context.getItemInHand();
			ItemStack fueledFurnace = FueledFurnace.create();
			if (!player.getAbilities().instabuild) {
				heldFurnaces.shrink(1);
			}
			if (heldFurnaces.isEmpty()) {
				player.setItemInHand(context.getHand(), fueledFurnace);
			} else if (!player.getInventory().add(fueledFurnace)) {
				player.drop(fueledFurnace, false);
			}
			context.getLevel().setBlock(lavaPosition, Blocks.AIR.defaultBlockState(), 3);
		}
		return true;
	}

	@Unique
	private BlockPos overcharged$findLavaSource(UseOnContext context) {
		BlockPos clickedPosition = context.getClickedPos();
		if (overcharged$isLavaSource(context, clickedPosition)) {
			return clickedPosition;
		}
		BlockPos adjacentPosition = clickedPosition.relative(context.getClickedFace());
		return overcharged$isLavaSource(context, adjacentPosition) ? adjacentPosition : null;
	}

	@Unique
	private boolean overcharged$isLavaSource(UseOnContext context, BlockPos position) {
		return context.getLevel().getFluidState(position).is(Fluids.LAVA)
			&& context.getLevel().getFluidState(position).isSource();
	}
}
