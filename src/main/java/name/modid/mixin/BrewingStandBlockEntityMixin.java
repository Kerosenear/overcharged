package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BrewingStandBlockEntity.class)
public class BrewingStandBlockEntityMixin {
	private static final int BASIC_FUEL_SLOT = 4;

	@Inject(method = "serverTick", at = @At("HEAD"))
	private static void modifyBrewingBehavior(
		Level level,
		BlockPos position,
		BlockState state,
		BrewingStandBlockEntity brewingStand,
		CallbackInfo callbackInfo
	) {
		BrewingStandBlockEntityAccessor accessor = (BrewingStandBlockEntityAccessor) brewingStand;
		if (state.is(Overcharged.BASIC_BREWING_STAND)) {
			ItemStack fuelStack = brewingStand.getItem(BASIC_FUEL_SLOT);
			if (accessor.overcharged$getFuel() <= 0 && fuelStack.is(Items.REDSTONE)) {
				accessor.overcharged$setFuel(1);
				fuelStack.shrink(1);
				brewingStand.setChanged();
			}
			return;
		}

		if (state.is(Blocks.BREWING_STAND) && accessor.overcharged$getBrewTime() > 0) {
			accessor.overcharged$setBrewTime(Math.max(1, accessor.overcharged$getBrewTime() - 3));
		}
	}

	@Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
	private void useOnlyRedstoneInBasicStand(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (slot == BASIC_FUEL_SLOT
			&& ((BrewingStandBlockEntity) (Object) this).getBlockState().is(Overcharged.BASIC_BREWING_STAND)) {
			callbackInfo.setReturnValue(stack.is(Items.REDSTONE));
		}
	}
}
