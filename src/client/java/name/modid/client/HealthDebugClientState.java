package name.modid.client;

public final class HealthDebugClientState {
	private static boolean enabled;

	private HealthDebugClientState() {
	}

	public static boolean isEnabled() {
		return enabled;
	}

	public static void setEnabled(boolean enabled) {
		HealthDebugClientState.enabled = enabled;
	}
}
