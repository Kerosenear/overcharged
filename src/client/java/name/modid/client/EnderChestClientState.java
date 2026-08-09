package name.modid.client;

import net.minecraft.client.Minecraft;

public final class EnderChestClientState {
	private static boolean available;
	private static long cooldownEndsAt;

	private EnderChestClientState() {
	}

	public static boolean isAvailable() {
		return available;
	}

	public static void setAvailable(boolean available) {
		EnderChestClientState.available = available;
	}

	public static void startCooldown(int ticks) {
		if (Minecraft.getInstance().level != null) {
			cooldownEndsAt = Minecraft.getInstance().level.getGameTime() + ticks;
		}
	}

	public static boolean isStashCooldownActive() {
		return Minecraft.getInstance().level != null
			&& Minecraft.getInstance().level.getGameTime() < cooldownEndsAt;
	}
}
