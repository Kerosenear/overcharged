package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.DragonFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class EnderApparitionEntity extends Monster implements GeoEntity {
	private static final RawAnimation IDLE_ANIMATION = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK_ANIMATION = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation MELEE_ANIMATION = RawAnimation.begin().thenPlay("attack_1");
	private static final RawAnimation FIREBALL_ANIMATION = RawAnimation.begin().thenPlay("attack_2");
	private static final RawAnimation DEATH_ANIMATION = RawAnimation.begin().thenPlay("death");
	private static final int FIREBALL_RELEASE_DELAY_TICKS = 14;
	private static final double RETALIATION_RADIUS = 32.0D;
	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
	private int fireballReleaseTicks = -1;

	public EnderApparitionEntity(EntityType<? extends EnderApparitionEntity> entityType, Level level) {
		super(entityType, level);
		xpReward = 5;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, 70.0D)
			.add(Attributes.MOVEMENT_SPEED, 0.3D)
			.add(Attributes.ATTACK_DAMAGE, 15.0D)
			.add(Attributes.FOLLOW_RANGE, 32.0D)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.35D);
	}

	public static boolean checkEnderApparitionSpawnRules(
		EntityType<EnderApparitionEntity> entityType,
		ServerLevelAccessor level,
		MobSpawnType spawnType,
		BlockPos position,
		RandomSource random
	) {
		return level.canSeeSky(position) && Monster.checkMonsterSpawnRules(entityType, level, spawnType, position, random);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, false));
		goalSelector.addGoal(3, new EnderApparitionFireballGoal(this, 100));
		goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8D, 20));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, LivingEntity.class, 8.0F));
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
			this,
			LivingEntity.class,
			10,
			true,
			false,
			target -> target.getType() != getType() && !target.isUnderWater()
		));
	}

	@Override
	public boolean isAlliedTo(Entity entity) {
		return entity.getType() == getType();
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit && !level().isClientSide && fireballReleaseTicks < 0) {
			triggerAnim("attack", "melee");
		}
		return hit;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.getDirectEntity() instanceof AreaEffectCloud cloud && cloud.getOwner() == this) {
			return false;
		}
		return super.hurt(source, amount);
	}

	@Override
	public void die(DamageSource source) {
		if (!level().isClientSide) {
			triggerAnim("death", "death");
		}
		super.die(source);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide && tickCount % 5 == 0) {
			makeNearbyMobsHostile();
		}
		if (!level().isClientSide && tickCount % 3 == 0 && level() instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.4D, getZ(), 2, 0.7D, 1.2D, 0.7D, 0.08D);
		}
		if (!level().isClientSide && getTarget() != null && getTarget().isUnderWater()) {
			setTarget(null);
		}
		if (!level().isClientSide && getTarget() != null) {
			Vec3 direction = getTarget().position().subtract(position());
			if (direction.horizontalDistanceSqr() > 1.0E-4D) {
				float desiredYaw = (float)(Mth.atan2(direction.z, direction.x) * 180.0D / Math.PI) - 90.0F;
				float yaw = Mth.rotLerp(0.35F, getYRot(), desiredYaw);
				setYRot(yaw);
				setYBodyRot(yaw);
				setYHeadRot(yaw);
			}
		}
		if (!level().isClientSide && tickCount % 20 == 0 && getHealth() < getMaxHealth()) {
			heal(1.0F);
		}
		if (!level().isClientSide && fireballReleaseTicks >= 0 && --fireballReleaseTicks == 0) {
			fireballReleaseTicks = -1;
			LivingEntity target = getTarget();
			if (target != null && target.isAlive()) {
				launchDragonFireball(target);
			}
		}
	}

	private void makeNearbyMobsHostile() {
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		for (Mob mob : serverLevel.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(RETALIATION_RADIUS))) {
			if (mob == this || mob.getType() == getType() || !mob.isAlive() || mob.isNoAi() || !canRetaliateAgainstApparition(mob)) {
				continue;
			}
			mob.setTarget(this);
			mob.getNavigation().moveTo(this, 1.0D);
		}
	}

	private boolean canRetaliateAgainstApparition(Mob mob) {
		// Every monster is hostile by design (including Creepers, which do not use an attack-damage attribute).
		// Outside that group, an attack-damage attribute identifies neutral mobs that can actually fight back.
		return mob.getType().getCategory() == MobCategory.MONSTER || mob.getAttribute(Attributes.ATTACK_DAMAGE) != null;
	}

	public boolean beginDragonFireballAttack() {
		if (fireballReleaseTicks >= 0) {
			return false;
		}
		fireballReleaseTicks = FIREBALL_RELEASE_DELAY_TICKS + 1;
		triggerAnim("attack", "fireball");
		return true;
	}

	private void launchDragonFireball(LivingEntity target) {
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		Vec3 origin = getEyePosition().add(getLookAngle().scale(0.8D));
		Vec3 direction = target.getEyePosition().subtract(origin).normalize();
		DragonFireball fireball = new DragonFireball(serverLevel, this, direction);
		fireball.setPos(origin);
		serverLevel.addFreshEntity(fireball);
	}

	private boolean isMovingFastEnoughForWalkAnimation() {
		return getDeltaMovement().horizontalDistanceSqr() > 0.0025D;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENDERMAN_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ENDERMAN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENDERMAN_DEATH;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "attack", 0, state ->
			state.setAndContinue(isMovingFastEnoughForWalkAnimation() ? WALK_ANIMATION : IDLE_ANIMATION)
		)
			.triggerableAnim("melee", MELEE_ANIMATION)
			.triggerableAnim("fireball", FIREBALL_ANIMATION));
		controllers.add(new AnimationController<>(this, "death", 0, state -> PlayState.STOP)
			.triggerableAnim("death", DEATH_ANIMATION)
			.setAnimationSpeed(1.8D));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}

	private static final class EnderApparitionFireballGoal extends Goal {
		private static final double FIREBALL_MIN_RANGE_SQR = 64.0D;
		private final EnderApparitionEntity apparition;
		private final int attackInterval;
		private int attackCooldown;

		private EnderApparitionFireballGoal(EnderApparitionEntity apparition, int attackInterval) {
			this.apparition = apparition;
			this.attackInterval = attackInterval;
		}

		@Override
		public boolean canUse() {
			LivingEntity target = apparition.getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public void start() {
			attackCooldown = 20;
		}

		@Override
		public void stop() {
		}

		@Override
		public void tick() {
			LivingEntity target = apparition.getTarget();
			if (target == null) {
				return;
			}
			if (apparition.distanceToSqr(target) < FIREBALL_MIN_RANGE_SQR
				|| !apparition.getSensing().hasLineOfSight(target)) {
				return;
			}
			if (--attackCooldown <= 0) {
				if (apparition.beginDragonFireballAttack()) {
					attackCooldown = attackInterval;
				}
			}
		}
	}
}
