package name.modid.client;

/** Allows exactly one fishing-rod action for each physical RMB press. */
public final class FishingInputGuard {
	private static boolean armed = true;

	private FishingInputGuard() {
	}

	public static boolean consumePress() {
		if (!armed) {
			return false;
		}
		armed = false;
		return true;
	}

	public static void update(boolean useKeyDown) {
		if (!useKeyDown) {
			armed = true;
		}
	}
}
