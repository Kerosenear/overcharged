package name.modid;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-side gust produced when a splash Potion of Wind shatters. */
public final class WindPotionEffects {
	private static final double RADIUS = 3.5D;

	private WindPotionEffects() {
	}

	public static void burst(Level level, Vec3 center) {
		if (level.isClientSide()) {
			return;
		}

		for (LivingEntity entity : level.getEntitiesOfClass(
			LivingEntity.class,
			AABB.ofSize(center, RADIUS * 2.0D, RADIUS * 2.0D, RADIUS * 2.0D),
			LivingEntity::isAlive
		)) {
			Vec3 offset = entity.position().subtract(center);
			double horizontalLength = Math.sqrt(offset.x * offset.x + offset.z * offset.z);
			if (horizontalLength > RADIUS) {
				continue;
			}
			double force = 1.0D - horizontalLength / RADIUS;
			Vec3 horizontal = horizontalLength < 0.001D
				? Vec3.ZERO
				: new Vec3(offset.x / horizontalLength, 0.0D, offset.z / horizontalLength);
			entity.setDeltaMovement(entity.getDeltaMovement().add(horizontal.scale(0.55D * force)).add(0.0D, 0.85D * force + 0.15D, 0.0D));
			entity.hurtMarked = true;
		}

		if (level instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, center.x, center.y, center.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
		}
		level.playSound(null, center.x, center.y, center.z, SoundEvents.WIND_CHARGE_BURST, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.0F);
	}
}
