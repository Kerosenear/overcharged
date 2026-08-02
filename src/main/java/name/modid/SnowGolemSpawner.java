package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public final class SnowGolemSpawner {
	private static final int CHECK_INTERVAL_TICKS = 200;
	private static final int SPAWN_CHANCE = 8;
	private static final int MIN_SPAWN_DISTANCE = 20;
	private static final int MAX_SPAWN_DISTANCE = 42;
	private static final int MAX_NEARBY_GOLEMS = 4;

	private SnowGolemSpawner() {
	}

	public static void tick(ServerPlayer player) {
		if (player.tickCount % CHECK_INTERVAL_TICKS != 0) {
			return;
		}

		ServerLevel level = player.serverLevel();
		if (!level.getBiome(player.blockPosition()).is(Biomes.ICE_SPIKES)
			&& !level.getBiome(player.blockPosition()).is(Biomes.SNOWY_PLAINS)) {
			return;
		}

		RandomSource random = level.random;
		if (random.nextInt(SPAWN_CHANCE) != 0) {
			return;
		}
		if (level.getEntitiesOfClass(SnowGolem.class, new AABB(player.blockPosition()).inflate(MAX_SPAWN_DISTANCE)).size() >= MAX_NEARBY_GOLEMS) {
			return;
		}

		for (int attempt = 0; attempt < 8; attempt++) {
			int distance = MIN_SPAWN_DISTANCE + random.nextInt(MAX_SPAWN_DISTANCE - MIN_SPAWN_DISTANCE + 1);
			BlockPos candidate = player.blockPosition().offset(
				random.nextBoolean() ? distance : -distance,
				0,
				random.nextInt(MAX_SPAWN_DISTANCE * 2 + 1) - MAX_SPAWN_DISTANCE
			);
			BlockPos spawnPosition = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, candidate);
			if (!level.getBiome(spawnPosition).is(Biomes.ICE_SPIKES)
				&& !level.getBiome(spawnPosition).is(Biomes.SNOWY_PLAINS)) {
				continue;
			}
			if (!level.getBlockState(spawnPosition.below()).isFaceSturdy(level, spawnPosition.below(), Direction.UP)) {
				continue;
			}

			SnowGolem golem = EntityType.SNOW_GOLEM.create(level);
			if (golem == null) {
				return;
			}
			golem.moveTo(spawnPosition.getX() + 0.5D, spawnPosition.getY(), spawnPosition.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
			if (!level.noCollision(golem)) {
				continue;
			}
			golem.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPosition), MobSpawnType.NATURAL, null);
			level.addFreshEntity(golem);
			return;
		}
	}
}
