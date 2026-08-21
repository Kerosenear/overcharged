package name.modid;

public interface PlayerValuables {
	int SLOT_COUNT = 4;

	int overcharged$getValuableCount(int slot);

	void overcharged$setValuableCount(int slot, int count);

	default void overcharged$addValuable(int slot, int count) {
		long total = (long) overcharged$getValuableCount(slot) + count;
		overcharged$setValuableCount(slot, (int) Math.min(Integer.MAX_VALUE, total));
	}

	default boolean overcharged$removeValuable(int slot, int count) {
		if (count <= 0 || overcharged$getValuableCount(slot) < count) {
			return false;
		}
		overcharged$setValuableCount(slot, overcharged$getValuableCount(slot) - count);
		return true;
	}
}
