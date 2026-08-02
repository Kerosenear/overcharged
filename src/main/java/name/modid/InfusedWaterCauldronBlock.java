package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public class InfusedWaterCauldronBlock extends LayeredCauldronBlock {
	public InfusedWaterCauldronBlock(CauldronInteraction.InteractionMap interactions, BlockBehaviour.Properties properties) {
		super(Biome.Precipitation.NONE, interactions, properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		super.animateTick(state, level, pos, random);
		if (!level.isClientSide) {
			return;
		}
		if (random.nextInt(40) == 0) {
			level.playLocalSound(pos, Overcharged.INFUSED_WATER_AMBIENT, SoundSource.BLOCKS, 0.2F, 1.0F, false);
		}
		if (random.nextInt(3) != 0) {
			return;
		}

		level.addParticle(
			Overcharged.INFUSED_WATER_SPARKLE,
			pos.getX() + 0.25D + random.nextDouble() * 0.5D,
			pos.getY() + 0.95D,
			pos.getZ() + 0.25D + random.nextDouble() * 0.5D,
			0.0D,
			0.012D,
			0.0D
		);
	}
}
