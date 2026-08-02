package name.modid;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class BucklerAbility {
	private static final long DURATION_TICKS = 60L;
	private static final Map<UUID, Long> ACTIVE_UNTIL = new HashMap<>();

	private BucklerAbility() {
	}

	public static void activate(ServerPlayer player) {
		ACTIVE_UNTIL.put(player.getUUID(), player.level().getGameTime() + DURATION_TICKS);
	}

	public static boolean isActive(ServerPlayer player) {
		return ACTIVE_UNTIL.getOrDefault(player.getUUID(), 0L) > player.level().getGameTime();
	}

	public static void tick(MinecraftServer server) {
		Iterator<Map.Entry<UUID, Long>> iterator = ACTIVE_UNTIL.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<UUID, Long> entry = iterator.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null || entry.getValue() <= player.level().getGameTime()) {
				iterator.remove();
				continue;
			}

			if (player.level().getGameTime() % 6L == 0L) {
				ServerPlayNetworking.send(player, new BucklerWindSoundPayload());
				player.serverLevel().sendParticles(
					ParticleTypes.CLOUD,
					player.getX(),
					player.getY() + 0.9D,
					player.getZ(),
					2,
					0.45D,
					0.3D,
					0.45D,
					0.005D
				);
			}
		}
	}
}
