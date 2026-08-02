package name.modid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(BoneMealItem.class)
public class BoneMealItemMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void growSugarCane(UseOnContext context, CallbackInfoReturnable<InteractionResult> callbackInfo) {
		Level level = context.getLevel();
		BlockPos position = context.getClickedPos();
		if (!level.getBlockState(position).is(Blocks.SUGAR_CANE)) {
			return;
		}

		if (level.isClientSide) {
			callbackInfo.setReturnValue(InteractionResult.SUCCESS);
			return;
		}

		if (tryGrowSugarCane(level, position)) {
			if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
				context.getItemInHand().shrink(1);
			}
			level.levelEvent(1505, position, 0);
			callbackInfo.setReturnValue(InteractionResult.SUCCESS);
		}
	}

	@Inject(method = "useOn", at = @At("RETURN"))
	private void growNearbyPlants(
		UseOnContext context,
		CallbackInfoReturnable<InteractionResult> callbackInfo
	) {
		Level level = context.getLevel();
		if (level.isClientSide || !callbackInfo.getReturnValue().consumesAction()) {
			return;
		}

		BlockPos origin = context.getClickedPos();
		List<BlockPos> candidates = new ArrayList<>();
		for (BlockPos candidate : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(2, 1, 2))) {
			if (!candidate.equals(origin)) {
				candidates.add(candidate.immutable());
			}
		}

		int targetPlants = 2 + level.random.nextInt(3);
		int grownPlants = 0;
		while (!candidates.isEmpty() && grownPlants < targetPlants) {
			BlockPos candidate = candidates.remove(level.random.nextInt(candidates.size()));
			ItemStack virtualBoneMeal = new ItemStack(Items.BONE_MEAL);
			if (tryGrowSugarCane(level, candidate) || BoneMealItem.growCrop(virtualBoneMeal, level, candidate)) {
				level.levelEvent(1505, candidate, 0);
				grownPlants++;
			}
		}
	}

	private static boolean tryGrowSugarCane(Level level, BlockPos position) {
		if (!level.getBlockState(position).is(Blocks.SUGAR_CANE)) {
			return false;
		}

		BlockPos base = position;
		while (level.getBlockState(base.below()).is(Blocks.SUGAR_CANE)) {
			base = base.below();
		}
		BlockPos top = position;
		while (level.getBlockState(top.above()).is(Blocks.SUGAR_CANE)) {
			top = top.above();
		}
		if (top.getY() - base.getY() >= 2 || !level.isEmptyBlock(top.above())) {
			return false;
		}

		level.setBlock(top.above(), Blocks.SUGAR_CANE.defaultBlockState(), 3);
		return true;
	}
}
