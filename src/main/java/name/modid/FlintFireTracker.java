package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

public class FlintFireTracker extends SavedData {
	private static final String DATA_NAME = "overcharged_flint_fires";
	private static final String FIRES_TAG = "Fires";
	private static final long PROTECTION_DURATION = 15L * 60L * 20L;
	private static final Factory<FlintFireTracker> FACTORY = new Factory<>(
		FlintFireTracker::new,
		FlintFireTracker::load,
		DataFixTypes.LEVEL
	);
	private final Map<Long, Long> expirationTimes = new HashMap<>();

	public static void protect(ServerLevel level, BlockPos pos) {
		FlintFireTracker tracker = get(level);
		tracker.expirationTimes.put(pos.asLong(), level.getGameTime() + PROTECTION_DURATION);
		tracker.setDirty();
	}

	public static boolean isProtected(ServerLevel level, BlockPos pos) {
		FlintFireTracker tracker = get(level);
		Long expirationTime = tracker.expirationTimes.get(pos.asLong());
		if (expirationTime == null) {
			return false;
		}
		if (level.getGameTime() < expirationTime) {
			return true;
		}
		tracker.expirationTimes.remove(pos.asLong());
		tracker.setDirty();
		return false;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		long[] fires = new long[expirationTimes.size() * 2];
		int index = 0;
		for (Map.Entry<Long, Long> entry : expirationTimes.entrySet()) {
			fires[index++] = entry.getKey();
			fires[index++] = entry.getValue();
		}
		tag.putLongArray(FIRES_TAG, fires);
		return tag;
	}

	private static FlintFireTracker load(CompoundTag tag, HolderLookup.Provider registries) {
		FlintFireTracker tracker = new FlintFireTracker();
		long[] fires = tag.getLongArray(FIRES_TAG);
		for (int index = 0; index + 1 < fires.length; index += 2) {
			tracker.expirationTimes.put(fires[index], fires[index + 1]);
		}
		return tracker;
	}

	private static FlintFireTracker get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}
}
