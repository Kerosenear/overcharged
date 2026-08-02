package name.modid.mixin;

import name.modid.FurnaceOverchargeProgress;
import name.modid.Overcharged;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class FurnaceOverchargeMixin implements FurnaceOverchargeProgress {
	private static final String CONTINUOUS_BURN_TICKS_TAG = "OverchargedContinuousBurnTicks";
	private static final int REQUIRED_CONTINUOUS_BURN_TICKS = 14_950;

	@Shadow
	private int litTime;

	@Unique
	private int overcharged$continuousBurnTicks;

	@Inject(method = "loadAdditional", at = @At("TAIL"))
	private void loadOverchargeProgress(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo callbackInfo) {
		overcharged$continuousBurnTicks = Math.max(0, tag.getInt(CONTINUOUS_BURN_TICKS_TAG));
	}

	@Inject(method = "saveAdditional", at = @At("TAIL"))
	private void saveOverchargeProgress(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo callbackInfo) {
		if (overcharged$continuousBurnTicks > 0) {
			tag.putInt(CONTINUOUS_BURN_TICKS_TAG, overcharged$continuousBurnTicks);
		}
	}

	@Inject(method = "serverTick", at = @At("RETURN"))
	private static void trackContinuousBurnTime(
		Level level,
		BlockPos position,
		BlockState state,
		AbstractFurnaceBlockEntity furnace,
		CallbackInfo callbackInfo
	) {
		if (!state.is(Blocks.FURNACE)) {
			return;
		}

		FurnaceOverchargeProgress progress = (FurnaceOverchargeProgress) furnace;
		if (((FurnaceOverchargeMixin) (Object) furnace).overcharged$isLit()) {
			int totalBurnTicks = progress.overcharged$getContinuousBurnTicks() + 1;
			progress.overcharged$setContinuousBurnTicks(totalBurnTicks);
			if (totalBurnTicks >= REQUIRED_CONTINUOUS_BURN_TICKS) {
				upgradeFurnace(level, position, state, furnace);
			}
		} else {
			progress.overcharged$setContinuousBurnTicks(0);
		}
	}

	@Unique
	private boolean overcharged$isLit() {
		return litTime > 0;
	}

	@Unique
	private static void upgradeFurnace(
		Level level,
		BlockPos position,
		BlockState state,
		AbstractFurnaceBlockEntity furnace
	) {
		CompoundTag savedFurnace = furnace.saveWithFullMetadata(level.registryAccess());
		BlockState upgradedState = Overcharged.OVERCHARGED_FURNACE.defaultBlockState()
			.setValue(AbstractFurnaceBlock.FACING, state.getValue(AbstractFurnaceBlock.FACING))
			.setValue(AbstractFurnaceBlock.LIT, state.getValue(AbstractFurnaceBlock.LIT));
		level.removeBlockEntity(position);
		level.setBlock(position, upgradedState, Block.UPDATE_ALL);
		BlockEntity upgradedFurnace = level.getBlockEntity(position);
		if (upgradedFurnace != null) {
			upgradedFurnace.loadWithComponents(savedFurnace, level.registryAccess());
			upgradedFurnace.setChanged();
		}
	}

	@Override
	public int overcharged$getContinuousBurnTicks() {
		return overcharged$continuousBurnTicks;
	}

	@Override
	public void overcharged$setContinuousBurnTicks(int ticks) {
		overcharged$continuousBurnTicks = Math.max(0, ticks);
	}
}
