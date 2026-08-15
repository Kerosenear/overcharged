package name.modid;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class HealthDebug {
	private static final Set<UUID> ENABLED_PLAYERS = new HashSet<>();

	private HealthDebug() {
	}

	public static void toggle(ServerPlayer player) {
		boolean enabled;
		if (ENABLED_PLAYERS.remove(player.getUUID())) {
			enabled = false;
		} else {
			ENABLED_PLAYERS.add(player.getUUID());
			enabled = true;
		}
		ServerPlayNetworking.send(player, new HealthDebugPayload(enabled));
		player.sendSystemMessage(Component.literal("Health debug " + (enabled ? "enabled" : "disabled")));
	}

	public static void sync(ServerPlayer player) {
		ServerPlayNetworking.send(player, new HealthDebugPayload(ENABLED_PLAYERS.contains(player.getUUID())));
	}
}
