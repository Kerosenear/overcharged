package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;

public final class RoseOfLapisGrowth {
	private static final int GROWTH_RADIUS = 10;
	private static final int MAX_FLOWERS = 4;
	private static final int PLACEMENT_ATTEMPTS = 4;

	private RoseOfLapisGrowth() {
	}

	public static void tryGrow(ServerLevel level, BlockPos cryingObsidian, RandomSource random) {
		if (random.nextInt(3) != 0 || countNearbyFlowers(level, cryingObsidian) >= MAX_FLOWERS) {
			return;
		}

		for (int attempt = 0; attempt < PLACEMENT_ATTEMPTS; attempt++) {
			int offsetX = random.nextInt(GROWTH_RADIUS * 2 + 1) - GROWTH_RADIUS;
			int offsetZ = random.nextInt(GROWTH_RADIUS * 2 + 1) - GROWTH_RADIUS;
			if (offsetX * offsetX + offsetZ * offsetZ > GROWTH_RADIUS * GROWTH_RADIUS) {
				continue;
			}

			for (int offsetY = GROWTH_RADIUS - 1; offsetY >= -GROWTH_RADIUS; offsetY--) {
				BlockPos ground = cryingObsidian.offset(offsetX, offsetY, offsetZ);
				BlockPos flowerPosition = ground.above();
				if (flowerPosition.distSqr(cryingObsidian) > GROWTH_RADIUS * GROWTH_RADIUS) {
					continue;
				}
				if (level.getBlockState(ground).is(Blocks.GRASS_BLOCK)
					&& level.isEmptyBlock(flowerPosition)
					&& Overcharged.ROSE_OF_LAPIS.defaultBlockState().canSurvive(level, flowerPosition)) {
					level.setBlock(flowerPosition, Overcharged.ROSE_OF_LAPIS.defaultBlockState(), 3);
					return;
				}
			}
		}
	}

	private static int countNearbyFlowers(ServerLevel level, BlockPos cryingObsidian) {
		int flowerCount = 0;
		for (BlockPos position : BlockPos.betweenClosed(
			cryingObsidian.offset(-GROWTH_RADIUS, -GROWTH_RADIUS, -GROWTH_RADIUS),
			cryingObsidian.offset(GROWTH_RADIUS, GROWTH_RADIUS, GROWTH_RADIUS)
		)) {
			if (position.distSqr(cryingObsidian) <= GROWTH_RADIUS * GROWTH_RADIUS
				&& level.getBlockState(position).is(Overcharged.ROSE_OF_LAPIS)) {
				flowerCount++;
				if (flowerCount >= MAX_FLOWERS) {
					return flowerCount;
				}
			}
		}
		return flowerCount;
	}
}
