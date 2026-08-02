package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.WaterFluid;

public abstract class InfusedWaterFluid extends WaterFluid {
	@Override
	public Fluid getFlowing() {
		return Overcharged.FLOWING_INFUSED_WATER;
	}

	@Override
	public Fluid getSource() {
		return Overcharged.INFUSED_WATER;
	}

	@Override
	public Item getBucket() {
		return Overcharged.INFUSED_WATER_BUCKET;
	}

	@Override
	protected boolean canConvertToSource(Level level) {
		return false;
	}

	@Override
	public BlockState createLegacyBlock(FluidState state) {
		return Overcharged.INFUSED_WATER_BLOCK.defaultBlockState()
			.setValue(LiquidBlock.LEVEL, getLegacyLevel(state));
	}

	@Override
	public boolean isSame(Fluid fluid) {
		return fluid == Overcharged.INFUSED_WATER || fluid == Overcharged.FLOWING_INFUSED_WATER;
	}

	@Override
	public void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
		super.animateTick(level, pos, state, random);
		if (!level.isClientSide) {
			return;
		}
		if (state.isSource() && random.nextInt(60) == 0) {
			level.playLocalSound(pos, Overcharged.INFUSED_WATER_AMBIENT, SoundSource.BLOCKS, 0.2F, 1.0F, false);
		}
		if (random.nextInt(3) != 0) {
			return;
		}

		level.addParticle(
			Overcharged.INFUSED_WATER_SPARKLE,
			pos.getX() + random.nextDouble(),
			pos.getY() + 0.9D,
			pos.getZ() + random.nextDouble(),
			0.0D,
			0.012D,
			0.0D
		);
	}

	public static class Flowing extends InfusedWaterFluid {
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

	public static class Source extends InfusedWaterFluid {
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
