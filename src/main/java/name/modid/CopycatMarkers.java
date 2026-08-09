package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class CopycatMarkers extends SavedData {
	private static final String DATA_NAME = "overcharged_copycat_markers";
	private static final String POSITIONS_TAG = "Positions";
	private static final Factory<CopycatMarkers> FACTORY = new Factory<>(
		CopycatMarkers::new,
		CopycatMarkers::load,
		DataFixTypes.LEVEL
	);
	private final Set<Long> positions = new HashSet<>();
	private static final java.util.Map<net.minecraft.resources.ResourceLocation, Set<Long>> CLIENT_POSITIONS = new java.util.HashMap<>();

	public static void mark(ServerLevel level, BlockPos position) {
		CopycatMarkers markers = get(level);
		if (markers.positions.add(position.asLong())) {
			markers.setDirty();
			syncPosition(level, position, true);
		}
	}

	public static boolean isCopycat(ServerLevel level, BlockPos position) {
		return get(level).positions.contains(position.asLong());
	}

	public static boolean isCopycat(BlockGetter level, BlockPos position) {
		if (level instanceof ServerLevel serverLevel) {
			return isCopycat(serverLevel, position);
		}
		if (level instanceof Level world) {
			return CLIENT_POSITIONS.getOrDefault(world.dimension().location(), Set.of()).contains(position.asLong());
		}
		return false;
	}

	public static void remove(ServerLevel level, BlockPos position) {
		CopycatMarkers markers = get(level);
		if (markers.positions.remove(position.asLong())) {
			markers.setDirty();
			syncPosition(level, position, false);
		}
	}

	public static void applyClientUpdate(CopycatMarkerPayload payload) {
		Set<Long> positions = CLIENT_POSITIONS.computeIfAbsent(payload.dimension(), ignored -> new HashSet<>());
		if (payload.marked()) {
			positions.add(payload.position());
		} else {
			positions.remove(payload.position());
		}
	}

	public static void sync(ServerPlayer player) {
		for (ServerLevel level : player.server.getAllLevels()) {
			for (long position : get(level).positions) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(
					player,
					new CopycatMarkerPayload(level.dimension().location(), position, true)
				);
			}
		}
	}

	private static void syncPosition(ServerLevel level, BlockPos position, boolean marked) {
		CopycatMarkerPayload payload = new CopycatMarkerPayload(level.dimension().location(), position.asLong(), marked);
		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, payload);
		}
	}

	public static void migrateLegacyCopycats(ServerLevel level, LevelChunk chunk) {
		for (var blockEntity : new ArrayList<>(chunk.getBlockEntities().values())) {
			if (!(blockEntity instanceof CopycatDustBlockEntity copycat) || !copycat.hasCopiedState()) {
				continue;
			}
			BlockPos position = copycat.getBlockPos();
			Block copiedBlock = copycat.getCopiedState().getBlock();
			if (copiedBlock == Overcharged.COPYCAT_DUST_BLOCK) {
				continue;
			}
			mark(level, position);
			level.setBlock(position, copycat.getCopiedState(), Block.UPDATE_ALL);
		}
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		long[] savedPositions = new long[positions.size()];
		int index = 0;
		for (long position : positions) {
			savedPositions[index++] = position;
		}
		tag.putLongArray(POSITIONS_TAG, savedPositions);
		return tag;
	}

	private static CopycatMarkers load(CompoundTag tag, HolderLookup.Provider registries) {
		CopycatMarkers markers = new CopycatMarkers();
		for (long position : tag.getLongArray(POSITIONS_TAG)) {
			markers.positions.add(position);
		}
		return markers;
	}

	private static CopycatMarkers get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}
}
