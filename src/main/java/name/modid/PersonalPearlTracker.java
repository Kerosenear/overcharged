package name.modid;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class PersonalPearlTracker {
	private static final double RETURN_CHANCE = 0.8D;
	private static final Map<UUID, TrackedPersonalPearl> TRACKED_PEARLS = new HashMap<>();
	private static final Map<UUID, EndermanLocation> ENDERMAN_LOCATIONS = new HashMap<>();
	private static final Map<UUID, ForcedEndermanChunk> FORCED_ENDERMAN_CHUNKS = new HashMap<>();

	private PersonalPearlTracker() {
	}

	public static void remember(EnderMan enderman) {
		ENDERMAN_LOCATIONS.put(
			enderman.getUUID(),
			new EndermanLocation(enderman.level().dimension(), enderman.blockPosition())
		);
	}

	public static Entity findAndLoad(
		ServerLevel currentLevel,
		UUID endermanId,
		EndermanLocation fallbackLocation
	) {
		Entity loadedEntity = currentLevel.getEntity(endermanId);
		if (loadedEntity != null) {
			return loadedEntity;
		}

		EndermanLocation location = ENDERMAN_LOCATIONS.getOrDefault(endermanId, fallbackLocation);
		if (location == null || !location.dimension().equals(currentLevel.dimension())) {
			return null;
		}

		ChunkPos chunk = new ChunkPos(location.position());
		boolean alreadyForced = currentLevel.getForcedChunks().contains(chunk.toLong());
		if (!alreadyForced) {
			currentLevel.setChunkForced(chunk.x, chunk.z, true);
			FORCED_ENDERMAN_CHUNKS.put(
				endermanId,
				new ForcedEndermanChunk(currentLevel, chunk)
			);
		}
		currentLevel.getChunk(chunk.x, chunk.z);
		Entity entity = currentLevel.getEntity(endermanId);
		if (entity == null) {
			ForcedEndermanChunk forcedChunk = FORCED_ENDERMAN_CHUNKS.remove(endermanId);
			if (forcedChunk != null) {
				forcedChunk.release();
			}
		}
		return entity;
	}

	public static void track(ThrownEnderpearl pearl, ItemStack returnedItem, EnderMan enderman) {
		ForcedEndermanChunk forcedChunk = FORCED_ENDERMAN_CHUNKS.remove(enderman.getUUID());
		TRACKED_PEARLS.put(
			pearl.getUUID(),
			new TrackedPersonalPearl(pearl, returnedItem.copy(), forcedChunk)
		);
	}

	public static void tick(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			for (Entity entity : level.getAllEntities()) {
				if (entity instanceof EnderMan enderman) {
					remember(enderman);
				}
			}
		}

		Iterator<TrackedPersonalPearl> iterator = TRACKED_PEARLS.values().iterator();
		while (iterator.hasNext()) {
			TrackedPersonalPearl trackedPearl = iterator.next();
			ThrownEnderpearl pearl = trackedPearl.pearl();
			if (!pearl.isRemoved()) {
				trackedPearl.updatePosition(pearl.position());
				continue;
			}

			if (pearl.level() instanceof ServerLevel level && level.getRandom().nextDouble() < RETURN_CHANCE) {
				Vec3 position = pearl.position().equals(Vec3.ZERO) ? trackedPearl.position() : pearl.position();
				level.addFreshEntity(new ItemEntity(
					level,
					position.x,
					position.y,
					position.z,
					trackedPearl.returnedItem().copy()
				));
			}
			trackedPearl.releaseForcedChunk();
			iterator.remove();
		}
	}

	private static final class TrackedPersonalPearl {
		private final ThrownEnderpearl pearl;
		private final ItemStack returnedItem;
		private final ForcedEndermanChunk forcedChunk;
		private Vec3 position;

		private TrackedPersonalPearl(
			ThrownEnderpearl pearl,
			ItemStack returnedItem,
			ForcedEndermanChunk forcedChunk
		) {
			this.pearl = pearl;
			this.returnedItem = returnedItem;
			this.forcedChunk = forcedChunk;
			position = pearl.position();
		}

		private ThrownEnderpearl pearl() {
			return pearl;
		}

		private ItemStack returnedItem() {
			return returnedItem;
		}

		private Vec3 position() {
			return position;
		}

		private void updatePosition(Vec3 updatedPosition) {
			position = updatedPosition;
		}

		private void releaseForcedChunk() {
			if (forcedChunk != null) {
				forcedChunk.release();
			}
		}
	}

	public record EndermanLocation(ResourceKey<Level> dimension, BlockPos position) {
	}

	private record ForcedEndermanChunk(ServerLevel level, ChunkPos chunk) {
		private void release() {
			level.setChunkForced(chunk.x, chunk.z, false);
		}
	}
}
