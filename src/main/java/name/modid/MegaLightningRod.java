package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.util.RandomSource;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Activates the amethyst mega lightning-rod construction. */
public final class MegaLightningRod {
	private static final Map<UUID, PendingStrike> PENDING_STRIKES = new HashMap<>();
	private static final int STRIKE_CHECK_TICKS = 5;
	private static final int LIGHTNING_ROD_ATTRACTION_RADIUS = 256;

	private MegaLightningRod() {
	}

	public static void attractAndTrackLightningBolt(LightningBolt lightningBolt, ServerLevel level) {
		BlockPos lightningTarget = lightningBolt.blockPosition();
		BlockPos closestRod = findClosestLightningRod(level, lightningBolt.blockPosition());
		if (closestRod != null) {
			// LightningBolt strikes the block directly below its own position.
			lightningBolt.moveTo(closestRod.getX() + 0.5D, closestRod.getY() + 1.0D, closestRod.getZ() + 0.5D);
			lightningTarget = closestRod.above();
		}
		PENDING_STRIKES.put(
			lightningBolt.getUUID(),
			new PendingStrike(level, lightningTarget.below().immutable(), level.getGameTime() + STRIKE_CHECK_TICKS)
		);
	}

	private static BlockPos findClosestLightningRod(ServerLevel level, BlockPos strikePos) {
		BlockPos closestRod = null;
		double closestDistance = Double.MAX_VALUE;
		int minimumChunkX = (strikePos.getX() - LIGHTNING_ROD_ATTRACTION_RADIUS) >> 4;
		int maximumChunkX = (strikePos.getX() + LIGHTNING_ROD_ATTRACTION_RADIUS) >> 4;
		int minimumChunkZ = (strikePos.getZ() - LIGHTNING_ROD_ATTRACTION_RADIUS) >> 4;
		int maximumChunkZ = (strikePos.getZ() + LIGHTNING_ROD_ATTRACTION_RADIUS) >> 4;

		for (int chunkX = minimumChunkX; chunkX <= maximumChunkX; chunkX++) {
			for (int chunkZ = minimumChunkZ; chunkZ <= maximumChunkZ; chunkZ++) {
				if (!level.hasChunk(chunkX, chunkZ)) {
					continue;
				}
				int minX = Math.max(strikePos.getX() - LIGHTNING_ROD_ATTRACTION_RADIUS, chunkX << 4);
				int maxX = Math.min(strikePos.getX() + LIGHTNING_ROD_ATTRACTION_RADIUS, (chunkX << 4) + 15);
				int minZ = Math.max(strikePos.getZ() - LIGHTNING_ROD_ATTRACTION_RADIUS, chunkZ << 4);
				int maxZ = Math.min(strikePos.getZ() + LIGHTNING_ROD_ATTRACTION_RADIUS, (chunkZ << 4) + 15);
				for (int x = minX; x <= maxX; x++) {
					for (int z = minZ; z <= maxZ; z++) {
						int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
						BlockPos candidate = new BlockPos(x, y, z);
						if (!(level.getBlockState(candidate).getBlock() instanceof LightningRodBlock)
							|| !level.canSeeSky(candidate)) {
							continue;
						}
						double distance = candidate.distSqr(strikePos);
						if (distance <= (double)LIGHTNING_ROD_ATTRACTION_RADIUS * LIGHTNING_ROD_ATTRACTION_RADIUS
							&& distance < closestDistance) {
							closestRod = candidate;
							closestDistance = distance;
						}
					}
				}
			}
		}
		return closestRod;
	}

	public static void tick() {
		Iterator<Map.Entry<UUID, PendingStrike>> iterator = PENDING_STRIKES.entrySet().iterator();
		while (iterator.hasNext()) {
			PendingStrike pendingStrike = iterator.next().getValue();
			BlockState state = pendingStrike.level().getBlockState(pendingStrike.strikePos());
			if (state.getBlock() instanceof LightningRodBlock lightningRod) {
				// Vanilla LightningBolt powers only Blocks.LIGHTNING_ROD. Apply the
				// same behaviour to this mod's iron and gold LightningRodBlocks.
				if (!state.is(Blocks.LIGHTNING_ROD)) {
					lightningRod.onLightningStrike(state, pendingStrike.level(), pendingStrike.strikePos());
				}
				iterator.remove();
			} else if (pendingStrike.level().getGameTime() >= pendingStrike.expiresAt()) {
				iterator.remove();
			}
		}
	}

	public static void onLightningRodStruck(ServerLevel level, BlockPos lightningRodPos) {
		if (matchesMegaRod(level, lightningRodPos)) {
			dischargeMegaRod(level, lightningRodPos);
		}
	}

	private static boolean matchesMegaRod(ServerLevel level, BlockPos lightningRodPos) {
		// The real saved build has an amethyst cross at its base, a two-block
		// amethyst mast, then the lightning rod. Other cells may contain anything.
		if (!level.getBlockState(lightningRodPos.below()).is(Blocks.AMETHYST_BLOCK)
			|| !level.getBlockState(lightningRodPos.below(2)).is(Blocks.AMETHYST_BLOCK)) {
			return false;
		}
		BlockPos base = lightningRodPos.below(3);
		return level.getBlockState(base).is(Blocks.AMETHYST_BLOCK)
			&& level.getBlockState(base.north()).is(Blocks.AMETHYST_BLOCK)
			&& level.getBlockState(base.south()).is(Blocks.AMETHYST_BLOCK)
			&& level.getBlockState(base.east()).is(Blocks.AMETHYST_BLOCK)
			&& level.getBlockState(base.west()).is(Blocks.AMETHYST_BLOCK);
	}

	private static void dischargeMegaRod(ServerLevel level, BlockPos lightningRodPos) {
		removeBlock(level, lightningRodPos);
		removeBlock(level, lightningRodPos.below());
		removeBlock(level, lightningRodPos.below(2));
		BlockPos base = lightningRodPos.below(3);
		removeBlock(level, base);
		removeBlock(level, base.north());
		removeBlock(level, base.south());
		removeBlock(level, base.east());
		removeBlock(level, base.west());
		carveShaft(level, base);
	}

	private static void carveShaft(ServerLevel level, BlockPos topOfShaft) {
		RandomSource random = RandomSource.create(topOfShaft.asLong() ^ level.getGameTime());
		int centerOffsetX = 0;
		int centerOffsetZ = 0;
		int radiusX = 2;
		int radiusZ = 2;
		for (int y = topOfShaft.getY(); y >= level.getMinBuildHeight(); y--) {
			// Keep the blast path coherent over multiple layers instead of making a
			// perfectly straight shaft with isolated side dents.
			if (random.nextFloat() < 0.38F) {
				centerOffsetX = clamp(centerOffsetX + random.nextInt(3) - 1, -3, 3);
			}
			if (random.nextFloat() < 0.38F) {
				centerOffsetZ = clamp(centerOffsetZ + random.nextInt(3) - 1, -3, 3);
			}
			if (random.nextFloat() < 0.44F) {
				radiusX = clamp(radiusX + random.nextInt(3) - 1, 2, 4);
			}
			if (random.nextFloat() < 0.44F) {
				radiusZ = clamp(radiusZ + random.nextInt(3) - 1, 2, 4);
			}
			carveBlastLayer(level, topOfShaft, y, centerOffsetX, centerOffsetZ, radiusX, radiusZ, random);
		}
	}

	private static void carveBlastLayer(
		ServerLevel level,
		BlockPos topOfShaft,
		int y,
		int centerOffsetX,
		int centerOffsetZ,
		int radiusX,
		int radiusZ,
		RandomSource random
	) {
		for (int x = -radiusX - 1; x <= radiusX + 1; x++) {
			for (int z = -radiusZ - 1; z <= radiusZ + 1; z++) {
				double normalizedDistance = (double)(x * x) / (radiusX * radiusX)
					+ (double)(z * z) / (radiusZ * radiusZ);
				// A small, independent variation on the edge produces rough stone
				// walls while the underlying ellipses keep the cavern connected.
				if (normalizedDistance <= 1.0D + (random.nextFloat() - 0.5F) * 0.28D) {
					removeBlock(level, new BlockPos(
						topOfShaft.getX() + centerOffsetX + x,
						y,
						topOfShaft.getZ() + centerOffsetZ + z
					));
				}
			}
		}
	}

	private static int clamp(int value, int minimum, int maximum) {
		return Math.max(minimum, Math.min(maximum, value));
	}

	private static void removeBlock(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.isAir() && state.getDestroySpeed(level, pos) >= 0.0F) {
			level.destroyBlock(pos, false);
		}
	}

	private record PendingStrike(ServerLevel level, BlockPos strikePos, long expiresAt) {
	}
}
