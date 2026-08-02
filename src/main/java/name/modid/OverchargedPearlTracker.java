package name.modid;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class OverchargedPearlTracker {
	private static final Map<UUID, TrackedPearl> TRACKED_PEARLS = new HashMap<>();

	private OverchargedPearlTracker() {
	}

	public static void track(ThrownEnderpearl pearl, Player owner) {
		TRACKED_PEARLS.put(pearl.getUUID(), new TrackedPearl(pearl, owner.getUUID()));
	}

	public static boolean isTracked(Entity entity) {
		return entity != null && TRACKED_PEARLS.containsKey(entity.getUUID());
	}

	public static boolean hasActivePearl(Player player) {
		return TRACKED_PEARLS.values().stream().anyMatch(trackedPearl -> trackedPearl.ownerId().equals(player.getUUID()) && !trackedPearl.pearl().isRemoved());
	}

	public static void tick() {
		Iterator<TrackedPearl> iterator = TRACKED_PEARLS.values().iterator();
		while (iterator.hasNext()) {
			TrackedPearl trackedPearl = iterator.next();
			ThrownEnderpearl pearl = trackedPearl.pearl();
			if (!pearl.isRemoved()) {
				trackedPearl.updatePosition(pearl.position());
				continue;
			}

			if (pearl.level() instanceof ServerLevel level && ThreadLocalRandom.current().nextDouble() < 0.6D) {
				Vec3 position = pearl.position();
				if (position.equals(Vec3.ZERO)) {
					position = trackedPearl.position();
				}
				level.addFreshEntity(new ItemEntity(level, position.x, position.y, position.z, new ItemStack(Overcharged.OVERCHARGED_ENDER_PEARL)));
			}
			iterator.remove();
		}
	}

	private static final class TrackedPearl {
		private final ThrownEnderpearl pearl;
		private final UUID ownerId;
		private Vec3 position;

		private TrackedPearl(ThrownEnderpearl pearl, UUID ownerId) {
			this.pearl = pearl;
			this.ownerId = ownerId;
			position = pearl.position();
		}

		private ThrownEnderpearl pearl() {
			return pearl;
		}

		private UUID ownerId() {
			return ownerId;
		}

		private Vec3 position() {
			return position;
		}

		private void updatePosition(Vec3 updatedPosition) {
			position = updatedPosition;
		}
	}
}
