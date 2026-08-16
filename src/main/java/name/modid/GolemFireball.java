package name.modid;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class GolemFireball extends LargeFireball {
	public GolemFireball(ServerLevel level, LivingEntity owner, Vec3 direction) {
		super(level, owner, direction, 1);
		accelerationPower = 0.2D;
		setDeltaMovement(getDeltaMovement().scale(2.0D));
	}

	@Override
	protected boolean shouldBurn() {
		return false;
	}

	@Override
	protected void onHit(HitResult hitResult) {
		if (!level().isClientSide) {
			if (hitResult instanceof EntityHitResult entityHitResult) {
				Entity owner = getOwner();
				DamageSource damageSource = owner instanceof LivingEntity livingOwner
					? damageSources().mobAttack(livingOwner)
					: damageSources().magic();
				entityHitResult.getEntity().hurt(damageSource, 3.0F);
			}
			level().explode(this, getX(), getY(), getZ(), 1.5F, false, Level.ExplosionInteraction.NONE);
			discard();
		}
	}
}
