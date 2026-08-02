package name.modid;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.WaterFluid;

public abstract class SludgeFluid extends WaterFluid {
	@Override
	public Fluid getFlowing() {
		return Overcharged.FLOWING_SLUDGE;
	}

	@Override
	public Fluid getSource() {
		return Overcharged.SLUDGE;
	}

	@Override
	public Item getBucket() {
		return Overcharged.SLUDGE_BUCKET;
	}

	@Override
	protected boolean canConvertToSource(Level level) {
		return false;
	}

	@Override
	public BlockState createLegacyBlock(FluidState state) {
		return Overcharged.SLUDGE_BLOCK.defaultBlockState()
			.setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
	}

	@Override
	public boolean isSame(Fluid fluid) {
		return fluid == Overcharged.SLUDGE || fluid == Overcharged.FLOWING_SLUDGE;
	}

	public static class Flowing extends SludgeFluid {
		@Override
		protected void createFluidStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Fluid, FluidState> builder) {
			super.createFluidStateDefinition(builder);
			builder.add(LEVEL);
		}

		@Override
		public int getAmount(FluidState state) {
			return state.getValue(LEVEL);
		}

		@Override
		public boolean isSource(FluidState state) {
			return false;
		}
	}

	public static class Source extends SludgeFluid {
		@Override
		public int getAmount(FluidState state) {
			return 8;
		}

		@Override
		public boolean isSource(FluidState state) {
			return true;
		}
	}
}
