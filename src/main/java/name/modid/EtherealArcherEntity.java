package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;

/** A flying archer which either lands a single devastating shot or escapes. */
public class EtherealArcherEntity extends Monster implements GeoEntity {
	private static final EntityDataAccessor<Boolean> RETURNING = SynchedEntityData.defineId(
		EtherealArcherEntity.class, EntityDataSerializers.BOOLEAN
	);
	private static final RawAnimation IDLE_ANIMATION = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation ATTACK_ANIMATION = RawAnimation.begin().thenPlay("attack_1");
	private static final RawAnimation RETURN_ANIMATION = RawAnimation.begin().thenPlay("return");
	private static final RawAnimation DEATH_ANIMATION = RawAnimation.begin().thenPlay("death");
	private static final int ATTACK_ANIMATION_TICKS = 116;
	private static final int SHOT_RELEASE_TICKS = 76;
	private static final int RETURN_ANIMATION_TICKS = 28;
	private static final double ATTACK_RANGE = 13.0D;
	private static final double ATTACK_RANGE_SQR = ATTACK_RANGE * ATTACK_RANGE;
	private static final double LASER_PARTICLE_INTERVAL = 0.45D;

	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
	private int attackTicks = -1;
	private int returnTicks = -1;
	private boolean shotFired;

	public EtherealArcherEntity(EntityType<? extends EtherealArcherEntity> entityType, Level level) {
		super(entityType, level);
		moveControl = new FlyingMoveControl(this, 20, true);
		setNoGravity(true);
		xpReward = 6;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, 20.0D)
			.add(Attributes.MOVEMENT_SPEED, 0.54D)
			.add(Attributes.FLYING_SPEED, 0.75D)
			.add(Attributes.FOLLOW_RANGE, 100.0D)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.45D);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(RETURNING, false);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
		navigation.setCanOpenDoors(false);
		navigation.setCanFloat(true);
		return navigation;
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(2, new EtherealArcherAttackGoal(this));
		goalSelector.addGoal(6, new EtherealArcherWanderGoal(this));
		// Keep tracking a detected player behind a wall so the attack goal can fly around it.
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return hasFiredShot() || isReturning() || super.isInvulnerableTo(source);
	}

	@Override
	public boolean addEffect(MobEffectInstance effect, Entity source) {
		boolean added = super.addEffect(effect, source);
		if (!level().isClientSide && effect.is(Overcharged.KINDNESS_EFFECT)) {
			acceptKindness();
		}
		return added;
	}

	/** Invoked by KindnessEffect as well, because instant splash effects are not added to the effect list. */
	public void acceptKindness() {
		if (level().isClientSide || isReturning() || hasFiredShot() || !isAlive()) {
			return;
		}
		ItemStack bow = new ItemStack(Overcharged.ELDER_GREAT_BOW);
		bow.set(DataComponents.DAMAGE, bow.getMaxDamage() - Math.max(1, Math.round(bow.getMaxDamage() * 0.05F)));
		spawnAtLocation(bow);
		beginReturn();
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
		setNoGravity(true);
		if (level().isClientSide) {
			return;
		}
		if (tickCount % 3 == 0 && level() instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() * 0.55D, getZ(),
				2, 0.32D, 0.55D, 0.32D, 0.005D);
		}

		if (isReturning()) {
			freezeInAir();
			if (--returnTicks <= 0) {
				discard();
			}
			return;
		}

		if (!isPreparingShot()) {
			return;
		}
		freezeInAir();
		LivingEntity target = getTarget();
		if (!shotFired && (target == null || !target.isAlive() || !hasShotPath(target))) {
			cancelShotAndRecover();
			return;
		}
		if (!shotFired && target != null) {
			faceTarget(target);
		}

		int elapsed = ATTACK_ANIMATION_TICKS - attackTicks;
		if (!shotFired && elapsed >= SHOT_RELEASE_TICKS) {
			shotFired = true;
			if (target != null && target.isAlive()) {
				fireLaser(target);
			}
		}
		if (--attackTicks <= 0) {
			discard();
		}
	}

	public boolean beginShot() {
		if (isPreparingShot() || isReturning() || hasFiredShot()) {
			return false;
		}
		attackTicks = ATTACK_ANIMATION_TICKS;
		shotFired = false;
		getNavigation().stop();
		triggerAnim("action", "attack");
		return true;
	}

	public boolean isPreparingShot() {
		return attackTicks >= 0;
	}

	public boolean hasFiredShot() {
		return shotFired;
	}

	public boolean isReturning() {
		return entityData.get(RETURNING);
	}

	public boolean hasShotPath(LivingEntity target) {
		return obstructingBlockCount(getLaserOrigin(), target.getEyePosition(), 2) <= 1;
	}

	/** Finds a clear, ranged firing position around the current target. */
	private Vec3 findShotPosition(LivingEntity target) {
		for (int attempt = 0; attempt < 20; attempt++) {
			double angle = getRandom().nextDouble() * Math.PI * 2.0D;
			// A nearby angle is valid too: the archer may close in where a cave is cramped.
			double distance = 1.5D + getRandom().nextDouble() * 11.5D;
			Vec3 candidate = new Vec3(
				target.getX() + Math.cos(angle) * distance,
				target.getY() + 1.0D + getRandom().nextDouble() * 4.0D,
				target.getZ() + Math.sin(angle) * distance
			);
			if (!level().noCollision(this, getBoundingBox().move(candidate.subtract(position())))) {
				continue;
			}
			Vec3 originAtCandidate = candidate.add(0.0D, getBbHeight() * 0.5D + 0.25D, 0.0D);
			if (obstructingBlockCount(originAtCandidate, target.getEyePosition(), 2) <= 1) {
				return candidate;
			}
		}
		return null;
	}

	private void beginReturn() {
		attackTicks = -1;
		returnTicks = RETURN_ANIMATION_TICKS;
		shotFired = false;
		entityData.set(RETURNING, true);
		setTarget(null);
		freezeInAir();
		triggerAnim("action", "return");
	}

	private void cancelShotAndRecover() {
		attackTicks = -1;
		shotFired = false;
		heal(getMaxHealth());
		getNavigation().stop();
		// The controller needs a fresh idle state before the archer can begin aiming again.
		triggerAnim("action", "idle_reset");
	}

	private void freezeInAir() {
		getNavigation().stop();
		setDeltaMovement(Vec3.ZERO);
	}

	private Vec3 getLaserOrigin() {
		return getBoundingBox().getCenter().add(0.0D, 0.25D, 0.0D);
	}

	private void fireLaser(LivingEntity target) {
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		Vec3 start = getLaserOrigin();
		Vec3 end = target.getEyePosition();
		if (obstructingBlockCount(start, end, 2) > 1) {
			return;
		}
		playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.7F, 1.0F);
		Vec3 direction = end.subtract(start);
		double length = direction.length();
		if (length < 1.0E-4D) {
			return;
		}
		Vec3 unit = direction.scale(1.0D / length);
		for (double distance = 0.0D; distance <= length; distance += LASER_PARTICLE_INTERVAL) {
			Vec3 point = start.add(unit.scale(distance));
			// Sonic Boom is the travelling particle used by the Warden's beam.
			serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, point.x, point.y, point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
		}
		float damage = target.getMaxHealth() * 0.25F;
		float remainingHealth = target.getHealth() - damage;
		target.setHealth(Math.max(0.0F, remainingHealth));
		if (remainingHealth <= 0.0F) {
			target.die(damageSources().magic());
		}
	}

	private int obstructingBlockCount(Vec3 start, Vec3 end, int stopAfter) {
		Vec3 direction = end.subtract(start);
		double length = direction.length();
		if (length < 1.0E-4D) {
			return 0;
		}
		Vec3 unit = direction.scale(1.0D / length);
		BlockPos previous = null;
		int blocks = 0;
		for (double distance = 0.0D; distance < length; distance += 0.2D) {
			BlockPos position = BlockPos.containing(start.add(unit.scale(distance)));
			if (position.equals(previous)) {
				continue;
			}
			previous = position;
			BlockState state = level().getBlockState(position);
			if (!state.getCollisionShape(level(), position).isEmpty() && ++blocks >= stopAfter) {
				return blocks;
			}
		}
		return blocks;
	}

	private void faceTarget(LivingEntity target) {
		Vec3 direction = target.position().subtract(position());
		if (direction.horizontalDistanceSqr() < 1.0E-4D) {
			return;
		}
		float yaw = (float)(Math.atan2(direction.z, direction.x) * 180.0D / Math.PI) - 90.0F;
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.GHAST_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.GHAST_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.GHAST_DEATH;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "action", 0, state -> state.setAndContinue(IDLE_ANIMATION))
			.triggerableAnim("attack", ATTACK_ANIMATION)
			.triggerableAnim("return", RETURN_ANIMATION)
			.triggerableAnim("idle_reset", IDLE_ANIMATION));
		controllers.add(new AnimationController<>(this, "death", 0, state -> PlayState.STOP)
			.triggerableAnim("death", DEATH_ANIMATION));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}

	private static final class EtherealArcherAttackGoal extends Goal {
		private final EtherealArcherEntity archer;
		private Vec3 firingPosition;
		private Vec3 navigationDestination;
		private int routeRefreshTicks;

		private EtherealArcherAttackGoal(EtherealArcherEntity archer) {
			this.archer = archer;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = archer.getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public void start() {
			firingPosition = null;
			navigationDestination = null;
			routeRefreshTicks = 0;
		}

		@Override
		public void tick() {
			LivingEntity target = archer.getTarget();
			if (target == null || !target.isAlive() || archer.isReturning() || archer.hasFiredShot()) {
				archer.getNavigation().stop();
				return;
			}
			if (archer.isPreparingShot()) {
				archer.freezeInAir();
				return;
			}

			archer.getLookControl().setLookAt(target, 45.0F, 45.0F);
			Vec3 offset = target.getEyePosition().subtract(archer.getLaserOrigin());
			boolean hasShotPath = archer.hasShotPath(target);
			if (hasShotPath && offset.lengthSqr() <= ATTACK_RANGE_SQR) {
				archer.getNavigation().stop();
				archer.beginShot();
				return;
			}
			Vec3 targetLead = target.position().add(target.getDeltaMovement().scale(12.0D)).add(0.0D, 1.0D, 0.0D);
			Vec3 destination = targetLead;
			if (!hasShotPath) {
				// A wall is blocking the laser. Find an open angle, but never stop chasing if none is found yet.
				if (firingPosition == null || archer.position().distanceToSqr(firingPosition) < 2.25D || routeRefreshTicks <= 0) {
					firingPosition = archer.findShotPosition(target);
				}
				if (firingPosition != null) {
					destination = firingPosition;
				}
			} else {
				firingPosition = null;
			}

			// FlyingPathNavigation routes around cave walls; refresh often enough to lead a sprinting player.
			if (--routeRefreshTicks <= 0 || navigationDestination == null
				|| navigationDestination.distanceToSqr(destination) > 4.0D) {
				navigationDestination = destination;
				routeRefreshTicks = 5;
				archer.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.7D);
			}
			// A path occasionally takes a moment to initialize. Keep direct flight active in that short gap.
			if (archer.getNavigation().isDone()) {
				archer.moveControl.setWantedPosition(destination.x, destination.y, destination.z, 1.7D);
			}
		}
	}

	private static final class EtherealArcherWanderGoal extends Goal {
		private final EtherealArcherEntity archer;
		private Vec3 destination;
		private int retargetTicks;

		private EtherealArcherWanderGoal(EtherealArcherEntity archer) {
			this.archer = archer;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return (archer.getTarget() == null || !archer.getTarget().isAlive())
				&& !archer.isPreparingShot() && !archer.isReturning() && !archer.hasFiredShot();
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public void tick() {
			if (destination == null || --retargetTicks <= 0 || archer.position().distanceToSqr(destination) < 2.25D) {
				for (int attempt = 0; attempt < 8; attempt++) {
					Vec3 candidate = archer.position().add(
						archer.getRandom().nextDouble() * 16.0D - 8.0D,
						archer.getRandom().nextDouble() * 8.0D - 4.0D,
						archer.getRandom().nextDouble() * 16.0D - 8.0D
					);
					if (archer.level().noCollision(archer, archer.getBoundingBox().move(candidate.subtract(archer.position())))) {
						destination = candidate;
						break;
					}
				}
				retargetTicks = 40 + archer.getRandom().nextInt(60);
			}
			if (destination != null) {
				archer.moveControl.setWantedPosition(destination.x, destination.y, destination.z, 0.55D);
			}
		}
	}
}
