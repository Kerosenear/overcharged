package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public final class SwampBarrier {
	private static final int MINIMUM_SWAMP_AREA = 16 * 16;
	private static final int BOTTOM_DEPTH = 15;
	private static final String SPAWN_CHECK_TAG = "overcharged_swamp_spawn_checked_v2";
	private static final String SPAWN_RELOCATION_PENDING_TAG = "overcharged_swamp_spawn_relocation_pending_v1";
	private static final int INITIAL_SPAWN_SEARCH_RADIUS = 128;
	private static final int INITIAL_SPAWN_ATTEMPTS_PER_TICK = 12;
	private static final int MAX_INITIAL_SPAWN_ATTEMPTS = 240;
	private static final Map<ServerLevel, Map<Long, Boolean>> PROTECTED_COLUMNS = new WeakHashMap<>();
	private static final Map<UUID, Long> LAST_TOUCH_MESSAGES = new HashMap<>();
	private static final Map<UUID, InitialSpawnSearch> INITIAL_SPAWN_SEARCHES = new HashMap<>();

	private SwampBarrier() {
	}

	public static void tick(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
			return;
		}
		tryRelocateInitialSpawn(player, level);
		if (level.getGameTime() % 5L != 0L) {
			return;
		}

		if (isActive(level)) {
			renderNearbyBarrier(player, level);
		}
	}

	public static boolean blocksMovement(ServerPlayer player, double x, double y, double z) {
		if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !isActive(level)) {
			return false;
		}
		return isInsideBarrier(level, player.blockPosition())
			!= isInsideBarrier(level, BlockPos.containing(x, y, z));
	}

	public static void notifyTouched(ServerPlayer player) {
		long gameTime = player.serverLevel().getGameTime();
		long lastMessageTime = LAST_TOUCH_MESSAGES.getOrDefault(player.getUUID(), Long.MIN_VALUE);
		if (gameTime - lastMessageTime >= 40L) {
			player.displayClientMessage(Component.literal("unknown forces protect all swamps"), true);
			LAST_TOUCH_MESSAGES.put(player.getUUID(), gameTime);
		}
	}

	public static void relocateInitialSpawn(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)
			|| level.dimension() != Level.OVERWORLD
			|| player.getTags().contains(SPAWN_CHECK_TAG)) {
			return;
		}

		// A join callback runs on the server thread.  Never call getHeight across a
		// large, unloaded area here: it can synchronously generate hundreds of
		// chunks and leave the newly connected client in an empty world for minutes.
		player.addTag(SPAWN_RELOCATION_PENDING_TAG);
		INITIAL_SPAWN_SEARCHES.put(player.getUUID(), new InitialSpawnSearch(player.blockPosition()));
	}

	private static void tryRelocateInitialSpawn(ServerPlayer player, ServerLevel level) {
		if (!player.getTags().contains(SPAWN_RELOCATION_PENDING_TAG) || level.getGameTime() % 20L != 0L) {
			return;
		}

		BlockPos currentPosition = player.blockPosition();
		if (!isColumnLoaded(level, currentPosition.getX(), currentPosition.getZ())) {
			return;
		}
		if (!isSwampColumn(level, currentPosition.getX(), currentPosition.getZ())) {
			finishInitialSpawnSearch(player);
			return;
		}

		InitialSpawnSearch search = INITIAL_SPAWN_SEARCHES.computeIfAbsent(
			player.getUUID(),
			ignored -> new InitialSpawnSearch(currentPosition)
		);
		for (int attempt = 0; attempt < INITIAL_SPAWN_ATTEMPTS_PER_TICK
			&& search.attempts() < MAX_INITIAL_SPAWN_ATTEMPTS; attempt++) {
			int radius = 16 + level.random.nextInt(INITIAL_SPAWN_SEARCH_RADIUS - 15);
			int x = search.origin().getX() + level.random.nextInt(radius * 2 + 1) - radius;
			int z = search.origin().getZ() + level.random.nextInt(radius * 2 + 1) - radius;
			search.incrementAttempts();

			Vec3 safePosition = findLoadedSafeSpawnPosition(level, x, z);
			if (safePosition == null) {
				continue;
			}
			player.teleportTo(level, safePosition.x, safePosition.y, safePosition.z, player.getYRot(), player.getXRot());
			finishInitialSpawnSearch(player);
			return;
		}

		if (search.attempts() >= MAX_INITIAL_SPAWN_ATTEMPTS) {
			finishInitialSpawnSearch(player);
		}
	}

	private static Vec3 findLoadedSafeSpawnPosition(ServerLevel level, int x, int z) {
		if (!isColumnLoaded(level, x, z) || isSwampColumn(level, x, z)) {
			return null;
		}
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		BlockPos position = new BlockPos(x, y, z);
		if (!level.isEmptyBlock(position)
			|| !level.isEmptyBlock(position.above())
			|| !level.getFluidState(position).isEmpty()
			|| !level.getBlockState(position.below()).isFaceSturdy(level, position.below(), Direction.UP)) {
			return null;
		}
		return new Vec3(x + 0.5D, y, z + 0.5D);
	}

	private static boolean isColumnLoaded(ServerLevel level, int x, int z) {
		return level.hasChunk(x >> 4, z >> 4);
	}

	private static void finishInitialSpawnSearch(ServerPlayer player) {
		player.removeTag(SPAWN_RELOCATION_PENDING_TAG);
		player.addTag(SPAWN_CHECK_TAG);
		INITIAL_SPAWN_SEARCHES.remove(player.getUUID());
	}

	private static boolean isActive(ServerLevel level) {
		return level.getDayTime() % 24000L < 12000L;
	}

	private static boolean isInsideBarrier(ServerLevel level, BlockPos position) {
		int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, position.getX(), position.getZ()) - 1;
		return position.getY() >= surfaceY - BOTTOM_DEPTH && isProtectedSwampColumn(level, position.getX(), position.getZ());
	}

	private static boolean isProtectedSwampColumn(ServerLevel level, int x, int z) {
		long key = BlockPos.asLong(x, 0, z);
		Map<Long, Boolean> cachedColumns = PROTECTED_COLUMNS.computeIfAbsent(level, ignored -> new HashMap<>());
		Boolean cached = cachedColumns.get(key);
		if (cached != null) {
			return cached;
		}
		if (!isSwampColumn(level, x, z)) {
			cachedColumns.put(key, false);
			return false;
		}

		Set<Long> visited = new HashSet<>();
		ArrayDeque<Column> pending = new ArrayDeque<>();
		pending.add(new Column(x, z));
		visited.add(key);
		while (!pending.isEmpty() && visited.size() < MINIMUM_SWAMP_AREA) {
			Column current = pending.removeFirst();
			for (int[] offset : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int nextX = current.x() + offset[0];
				int nextZ = current.z() + offset[1];
				long nextKey = BlockPos.asLong(nextX, 0, nextZ);
				if (visited.add(nextKey) && isSwampColumn(level, nextX, nextZ)) {
					pending.addLast(new Column(nextX, nextZ));
				} else if (!isSwampColumn(level, nextX, nextZ)) {
					visited.remove(nextKey);
				}
			}
		}

		boolean protectedSwamp = visited.size() >= MINIMUM_SWAMP_AREA;
		for (long visitedKey : visited) {
			cachedColumns.put(visitedKey, protectedSwamp);
		}
		return protectedSwamp;
	}

	private static boolean isSwampColumn(ServerLevel level, int x, int z) {
		int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
		Holder<Biome> biome = level.getBiome(new BlockPos(x, surfaceY, z));
		return biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP);
	}

	private static void renderNearbyBarrier(ServerPlayer player, ServerLevel level) {
		int centerX = player.getBlockX();
		int centerZ = player.getBlockZ();
		for (int x = centerX - 5; x <= centerX + 5; x++) {
			for (int z = centerZ - 5; z <= centerZ + 5; z++) {
				boolean protectedColumn = isProtectedSwampColumn(level, x, z);
				if (protectedColumn != isProtectedSwampColumn(level, x + 1, z)) {
					renderBarrierSegment(player, level, x + 1.0D, z + 0.5D);
				}
				if (protectedColumn != isProtectedSwampColumn(level, x, z + 1)) {
					renderBarrierSegment(player, level, x + 0.5D, z + 1.0D);
				}
			}
		}
	}

	private static void renderBarrierSegment(ServerPlayer player, ServerLevel level, double x, double z) {
		int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, (int)Math.floor(x), (int)Math.floor(z)) - 1;
		int barrierBottomY = surfaceY - BOTTOM_DEPTH;
		int startY = Math.max(player.getBlockY() - 2, barrierBottomY);
		for (int offsetY = 0; offsetY < 7; offsetY++) {
			level.sendParticles(player, ParticleTypes.END_ROD, true, x, startY + offsetY + 0.5D, z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
		}
	}

	private record Column(int x, int z) {
	}

	private static final class InitialSpawnSearch {
		private final BlockPos origin;
		private int attempts;

		private InitialSpawnSearch(BlockPos origin) {
			this.origin = origin.immutable();
		}

		private BlockPos origin() {
			return origin;
		}

		private int attempts() {
			return attempts;
		}

		private void incrementAttempts() {
			attempts++;
		}
	}
}
