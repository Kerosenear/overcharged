package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CryingObsidianBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public class InfusedBedrockBlock extends CryingObsidianBlock {
	public InfusedBedrockBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos position, RandomSource random) {
		if (random.nextInt(5) != 0) {
			return;
		}

		Direction direction = Direction.getRandom(random);
		if (direction == Direction.UP) {
			return;
		}

		BlockPos adjacentPosition = position.relative(direction);
		BlockState adjacentState = level.getBlockState(adjacentPosition);
		if (state.canOcclude() && adjacentState.isFaceSturdy(level, adjacentPosition, direction.getOpposite())) {
			return;
		}

		double x = direction.getStepX() == 0 ? random.nextDouble() : 0.5 + direction.getStepX() * 0.6;
		double y = direction.getStepY() == 0 ? 0.12 + random.nextDouble() * 0.42 : 0.5 + direction.getStepY() * 0.6;
		double z = direction.getStepZ() == 0 ? random.nextDouble() : 0.5 + direction.getStepZ() * 0.6;
		level.addParticle(
			Overcharged.INFUSED_BEDROCK_DRIP_HANG,
			position.getX() + x,
			position.getY() + y,
			position.getZ() + z,
			0.0,
			0.0,
			0.0
		);
	}
}
