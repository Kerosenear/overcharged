package name.modid.client;

public final class EnderChestClientState {
	private static boolean available;

	private EnderChestClientState() {
	}

	public static boolean isAvailable() {
		return available;
	}

	public static void setAvailable(boolean available) {
		EnderChestClientState.available = available;
	}
}
