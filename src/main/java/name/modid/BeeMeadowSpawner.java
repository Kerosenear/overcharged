package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class BeeMeadowSpawner {
	private static final int FLOWER_RADIUS = 10;
	private static final int REQUIRED_FLOWER_TYPES = 6;
	private static final int MAX_HOMELESS_BEES = 4;
	private static final int SPAWN_CHANCE = 120;

	private BeeMeadowSpawner() {
	}

	public static void trySpawn(ServerLevel level, BlockPos center, RandomSource random) {
		if (random.nextInt(SPAWN_CHANCE) != 0) {
			return;
		}
		AABB area = new AABB(center).inflate(FLOWER_RADIUS);
		int homelessBees = level.getEntitiesOfClass(Bee.class, area, bee -> bee.isAlive() && !bee.hasHive()).size();
		if (homelessBees >= MAX_HOMELESS_BEES) {
			return;
		}

		Set<Block> flowerTypes = new HashSet<>();
		List<BlockPos> flowers = new ArrayList<>();
		for (BlockPos position : BlockPos.betweenClosed(
			center.offset(-FLOWER_RADIUS, -FLOWER_RADIUS, -FLOWER_RADIUS),
			center.offset(FLOWER_RADIUS, FLOWER_RADIUS, FLOWER_RADIUS)
		)) {
			if (center.distSqr(position) > FLOWER_RADIUS * FLOWER_RADIUS) {
				continue;
			}

			var state = level.getBlockState(position);
			if (state.is(BlockTags.FLOWERS)) {
				flowerTypes.add(state.getBlock());
				flowers.add(position.immutable());
			}
		}

		if (flowerTypes.size() < REQUIRED_FLOWER_TYPES || flowers.isEmpty()) {
			return;
		}

		for (int attempt = 0; attempt < Math.min(flowers.size(), 12); attempt++) {
			BlockPos flowerPosition = flowers.get(random.nextInt(flowers.size()));
			BlockPos spawnPosition = flowerPosition.above();
			Bee bee = EntityType.BEE.create(level);
			if (bee == null) {
				return;
			}

			bee.moveTo(
				spawnPosition.getX() + 0.5D,
				spawnPosition.getY() + 0.1D,
				spawnPosition.getZ() + 0.5D,
				random.nextFloat() * 360.0F,
				0.0F
			);
			if (!level.noCollision(bee)) {
				continue;
			}

			bee.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPosition), MobSpawnType.NATURAL, null);
			level.addFreshEntity(bee);
			return;
		}
	}
}
