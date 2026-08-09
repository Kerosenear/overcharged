package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SmallLavaPoolFeature extends Feature<NoneFeatureConfiguration> {
	private static final Direction[] HORIZONTAL_DIRECTIONS = {
		Direction.NORTH,
		Direction.SOUTH,
		Direction.WEST,
		Direction.EAST
	};

	public SmallLavaPoolFeature() {
		super(NoneFeatureConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		WorldGenLevel level = context.level();
		RandomSource random = context.random();
		BlockPos center = context.origin().below();
		int sourceCount = 1 + random.nextInt(3);
		List<BlockPos> pool = new ArrayList<>();
		Set<BlockPos> selected = new HashSet<>();

		if (!isUsablePoolFloor(level, center)) {
			return false;
		}
		pool.add(center);
		selected.add(center);

		for (int attempt = 0; attempt < 24 && pool.size() < sourceCount; attempt++) {
			BlockPos origin = pool.get(random.nextInt(pool.size()));
			BlockPos position = origin.relative(HORIZONTAL_DIRECTIONS[random.nextInt(HORIZONTAL_DIRECTIONS.length)]);
			if (selected.contains(position) || !isUsablePoolFloor(level, position)) {
				continue;
			}
			pool.add(position);
			selected.add(position);
		}

		if (pool.isEmpty() || !isNaturallyContained(level, selected)) {
			return false;
		}

		boolean magmaPool = random.nextInt(3) == 0;
		for (BlockPos position : pool) {
			level.setBlock(position.below(), Blocks.STONE.defaultBlockState(), 3);
			for (Direction direction : HORIZONTAL_DIRECTIONS) {
				BlockPos neighbor = position.relative(direction);
				if (!selected.contains(neighbor)) {
					level.setBlock(neighbor, Blocks.STONE.defaultBlockState(), 3);
				}
			}
			placeScatteredStone(level, random, position, selected);
			if (magmaPool) {
				level.setBlock(position, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
			} else {
				level.setBlock(position, Blocks.LAVA.defaultBlockState(), 3);
				level.scheduleTick(position, Fluids.LAVA, 0);
			}
		}
		return true;
	}

	private static void placeScatteredStone(
		WorldGenLevel level,
		RandomSource random,
		BlockPos center,
		Set<BlockPos> pool
	) {
		for (int xOffset = -2; xOffset <= 2; xOffset++) {
			for (int zOffset = -2; zOffset <= 2; zOffset++) {
				if (Math.max(Math.abs(xOffset), Math.abs(zOffset)) != 2 || random.nextFloat() >= 0.35F) {
					continue;
				}
				BlockPos position = center.offset(xOffset, 0, zOffset);
				if (!pool.contains(position) && level.getBlockState(position).isSolid()) {
					level.setBlock(position, Blocks.STONE.defaultBlockState(), 3);
				}
			}
		}
	}

	private static boolean isUsablePoolFloor(WorldGenLevel level, BlockPos position) {
		return level.getBlockState(position).isSolid()
			&& level.getBlockState(position.below()).isSolid()
			&& level.isEmptyBlock(position.above());
	}

	private static boolean isNaturallyContained(WorldGenLevel level, Set<BlockPos> pool) {
		for (BlockPos position : pool) {
			for (Direction direction : HORIZONTAL_DIRECTIONS) {
				BlockPos neighbor = position.relative(direction);
				if (!pool.contains(neighbor) && !level.getBlockState(neighbor).isSolid()) {
					return false;
				}
			}
		}
		return true;
	}
}
