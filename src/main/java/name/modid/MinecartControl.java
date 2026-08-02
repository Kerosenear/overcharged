package name.modid;

import name.modid.mixin.LivingEntityInputAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

public final class MinecartControl {
	private static final double ACCELERATION_PER_TICK = 0.08D;
	private static final double STRAIGHT_MAX_SPEED = 0.8D;
	private static final Map<AbstractMinecart, Vec3> LAST_MOVEMENT_DIRECTIONS = new WeakHashMap<>();

	private MinecartControl() {
	}

	public static void tick(ServerPlayer player) {
		if (!(player.getVehicle() instanceof AbstractMinecart minecart)) {
			return;
		}

		float input = ((LivingEntityInputAccessor) player).overcharged$getForwardInput();
		if (Math.abs(input) < 0.01F) {
			return;
		}

		Vec3 velocity = minecart.getDeltaMovement();
		if (input < 0.0F) {
			minecart.setDeltaMovement(velocity.x * 0.65D, velocity.y, velocity.z * 0.65D);
			return;
		}

		Vec3 horizontalVelocity = new Vec3(velocity.x, 0.0D, velocity.z);
		Vec3 forwardDirection = LAST_MOVEMENT_DIRECTIONS.computeIfAbsent(minecart, ignored -> getPlayerForwardDirection(player));
		if (horizontalVelocity.lengthSqr() > 0.0001D) {
			forwardDirection = horizontalVelocity.normalize();
			LAST_MOVEMENT_DIRECTIONS.put(minecart, forwardDirection);
		}

		Vec3 acceleratedVelocity = velocity.add(forwardDirection.scale(input * ACCELERATION_PER_TICK));
		minecart.setDeltaMovement(limitHorizontalSpeed(acceleratedVelocity, STRAIGHT_MAX_SPEED));
	}

	private static Vec3 getPlayerForwardDirection(ServerPlayer player) {
		double yawRadians = Math.toRadians(player.getYRot());
		return new Vec3(-Math.sin(yawRadians), 0.0D, Math.cos(yawRadians));
	}

	private static Vec3 limitHorizontalSpeed(Vec3 velocity, double maxSpeed) {
		Vec3 horizontal = new Vec3(velocity.x, 0.0D, velocity.z);
		if (horizontal.lengthSqr() <= maxSpeed * maxSpeed) {
			return velocity;
		}
		Vec3 limited = horizontal.normalize().scale(maxSpeed);
		return new Vec3(limited.x, velocity.y, limited.z);
	}

}
