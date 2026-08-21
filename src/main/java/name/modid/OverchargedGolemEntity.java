package name.modid;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.ArrayList;
import java.util.List;

public class OverchargedGolemEntity extends Monster implements GeoEntity {
	private static final EntityDataAccessor<Integer> DAMAGE_STAGE = SynchedEntityData.defineId(
		OverchargedGolemEntity.class,
		EntityDataSerializers.INT
	);
	private static final EntityDataAccessor<Integer> DEATH_SEQUENCE_TICKS = SynchedEntityData.defineId(
		OverchargedGolemEntity.class,
		EntityDataSerializers.INT
	);
	private static final RawAnimation IDLE_ANIMATION = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK_ANIMATION = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation FIREBALL_ANIMATION = RawAnimation.begin().thenPlay("attack_1");
	private static final RawAnimation OVERCHARGE_ANIMATION = RawAnimation.begin().thenPlay("attack_2");
	private static final RawAnimation DEATH_ANIMATION = RawAnimation.begin().thenPlay("death");
	private static final int FIREBALL_COOLDOWN_TICKS = 20 * 4;
	private static final int FIREBALL_RELEASE_TICKS = 16;
	private static final int FIREBALL_ANIMATION_TICKS = 30;
	private static final int OVERCHARGE_ANIMATION_TICKS = 20 * 6;
	private static final int OVERCHARGE_EXPLOSION_TICKS = 34;
	private static final int RESET_TEXTURE_TICKS = 35;
	private static final double OVERCHARGE_EXPLOSION_RADIUS = 7.5D;
	private static final float OVERCHARGE_MAX_DAMAGE = 20.0F;
	private static final int DEATH_ANIMATION_TICKS = 63;
	private static final int DEATH_FLASH_START_TICKS = 31;
	private static final int FINAL_DEATH_TICKS = 10;
	private static final float CREEPER_EXPLOSION_POWER = 3.0F;
	private static final int PHASE_RESET_DELAY_TICKS = 20 * 10;
	private static final ResourceLocation STAGE_SPEED_MODIFIER = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID, "overcharged_golem_stage_speed"
	);

	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
	private int fireballReleaseTicks = -1;
	private int fireballAnimationTicks;
	private int nextFireballAttackTick;
	private int overchargeTicks = -1;
	private int overchargeExplosionTicks = -1;
	private int resetTextureTicks = -1;
	private int deathSequenceTicks = -1;
	private DamageSource deathSequenceSource;
	private boolean finalDeathStarted;
	private boolean deathExplosionTriggered;
	private int lastDamageTick = -1;

	public OverchargedGolemEntity(EntityType<? extends OverchargedGolemEntity> entityType, Level level) {
		super(entityType, level);
		xpReward = 10;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, 55.0D)
			.add(Attributes.MOVEMENT_SPEED, 0.25D)
			.add(Attributes.FOLLOW_RANGE, 32.0D)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.5D);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DAMAGE_STAGE, 0);
		builder.define(DEATH_SEQUENCE_TICKS, -1);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new OverchargedGolemRangedGoal(this));
		goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8D, 40));
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (isOvercharging() || isDeathSequence()) {
			return false;
		}

		boolean damaged = super.hurt(source, amount);
		if (!damaged || amount <= 0.0F) {
			return damaged;
		}

		int newDamageStage = Math.min(3, getDamageStage() + 1);
		lastDamageTick = tickCount;
		setDamageStage(newDamageStage);
		if (newDamageStage == 3 && !isDeadOrDying()) {
			beginOverchargeSequence();
		}
		return true;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return isOvercharging() || isDeathSequence() || super.isInvulnerableTo(source);
	}

	@Override
	public void die(DamageSource source) {
		if (!level().isClientSide && !finalDeathStarted && !isDeathSequence()) {
			setDamageStage(3);
			deathSequenceTicks = DEATH_ANIMATION_TICKS;
			deathSequenceSource = source;
			entityData.set(DEATH_SEQUENCE_TICKS, deathSequenceTicks);
			setHealth(1.0F);
			fireballReleaseTicks = -1;
			fireballAnimationTicks = 0;
			getNavigation().stop();
			triggerAnim("death", "death");
			return;
		}
		super.die(source);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level().isClientSide) {
			return;
		}
		if (isDeathSequence()) {
			stopSequenceMovement();
			advanceDeathSequence();
			return;
		}
		if (getDamageStage() > 0 && !isOvercharging() && lastDamageTick >= 0
			&& tickCount - lastDamageTick >= PHASE_RESET_DELAY_TICKS) {
			resetDamagePhase();
		}
		if (tickCount % 4 == 0 && level() instanceof ServerLevel serverLevel) {
			emitAmbientParticles(serverLevel);
		}

		if (fireballAnimationTicks > 0) {
			fireballAnimationTicks--;
		}
		if (fireballReleaseTicks >= 0 && --fireballReleaseTicks == 0) {
			fireballReleaseTicks = -1;
			LivingEntity target = getTarget();
			if (target != null && target.isAlive()) {
				launchFireball(target);
			}
		}
		if (overchargeTicks >= 0) {
			stopSequenceMovement();
			overchargeTicks--;
			if (overchargeExplosionTicks >= 0 && --overchargeExplosionTicks == 0) {
				triggerOverchargeExplosion();
			}
			if (resetTextureTicks >= 0 && --resetTextureTicks == 0) {
				setDamageStage(0);
			}
			if (overchargeTicks == 0) {
				overchargeTicks = -1;
				overchargeExplosionTicks = -1;
				resetTextureTicks = -1;
			}
		}
	}

	public boolean beginFireballAttack() {
		if (isBusy() || tickCount < nextFireballAttackTick) {
			return false;
		}
		nextFireballAttackTick = tickCount + scaledTicks(FIREBALL_COOLDOWN_TICKS);
		fireballReleaseTicks = scaledTicks(FIREBALL_RELEASE_TICKS);
		fireballAnimationTicks = scaledTicks(FIREBALL_ANIMATION_TICKS);
		getNavigation().stop();
		LivingEntity target = getTarget();
		if (target != null) {
			faceTarget(target);
		}
		triggerAnim("main", "fireball");
		return true;
	}

	public boolean isBusy() {
		return isOvercharging() || isDeathSequence() || fireballAnimationTicks > 0;
	}

	public boolean isOvercharging() {
		return overchargeTicks >= 0;
	}

	public boolean isDeathSequence() {
		return deathSequenceTicks >= 0;
	}

	public float getDeathFlashProgress() {
		int remainingTicks = entityData.get(DEATH_SEQUENCE_TICKS);
		if (remainingTicks < 0) {
			return 0.0F;
		}
		int elapsedTicks = DEATH_ANIMATION_TICKS - remainingTicks;
		if (elapsedTicks < DEATH_FLASH_START_TICKS) {
			return 0.0F;
		}
		float progress = Mth.clamp(
			(elapsedTicks - DEATH_FLASH_START_TICKS) / (float)(DEATH_ANIMATION_TICKS - DEATH_FLASH_START_TICKS),
			0.0F,
			1.0F
		);
		int pulse = (int)(progress * progress * 12.0F);
		return pulse % 2 == 0 ? 0.0F : Mth.clamp(progress, 0.3F, 0.9F);
	}

	public int getDamageStage() {
		return entityData.get(DAMAGE_STAGE);
	}

	private void setDamageStage(int stage) {
		entityData.set(DAMAGE_STAGE, Mth.clamp(stage, 0, 3));
		updateStageSpeed();
	}

	public double getStageSpeedMultiplier() {
		return switch (getDamageStage()) {
			case 1 -> 1.25D;
			case 2 -> 1.5D;
			default -> 1.0D;
		};
	}

	private int scaledTicks(int baseTicks) {
		return Math.max(1, (int)Math.ceil(baseTicks / getStageSpeedMultiplier()));
	}

	private void updateStageSpeed() {
		if (level().isClientSide) {
			return;
		}
		var movementSpeed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (movementSpeed == null) {
			return;
		}
		movementSpeed.removeModifier(STAGE_SPEED_MODIFIER);
		double amount = 0.25D * (getStageSpeedMultiplier() - 1.0D);
		if (amount > 0.0D) {
			movementSpeed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
				STAGE_SPEED_MODIFIER, amount,
				net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE
			));
		}
	}

	private void resetDamagePhase() {
		lastDamageTick = -1;
		setDamageStage(0);
		setHealth(getMaxHealth());
	}

	private void beginOverchargeSequence() {
		overchargeTicks = OVERCHARGE_ANIMATION_TICKS;
		overchargeExplosionTicks = OVERCHARGE_EXPLOSION_TICKS;
		resetTextureTicks = RESET_TEXTURE_TICKS;
		fireballReleaseTicks = -1;
		fireballAnimationTicks = 0;
		getNavigation().stop();
		setHealth(getMaxHealth());
		triggerAnim("main", "overcharge");
	}

	private void stopSequenceMovement() {
		getNavigation().stop();
		Vec3 velocity = getDeltaMovement();
		setDeltaMovement(0.0D, velocity.y, 0.0D);
	}

	private void advanceDeathSequence() {
		deathSequenceTicks--;
		entityData.set(DEATH_SEQUENCE_TICKS, deathSequenceTicks);
		if (!finalDeathStarted && deathSequenceTicks == FINAL_DEATH_TICKS) {
			finalDeathStarted = true;
			setHealth(0.0F);
			super.die(deathSequenceSource == null ? damageSources().generic() : deathSequenceSource);
		}
		if (deathSequenceTicks == 0) {
			triggerDeathExplosion();
			deathSequenceTicks = -1;
			entityData.set(DEATH_SEQUENCE_TICKS, -1);
		}
	}

	private void launchFireball(LivingEntity target) {
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		Vec3 origin = getEyePosition().add(0.0D, -0.25D, 0.0D);
		Vec3 direction = target.getEyePosition().subtract(origin).normalize();
		GolemFireball fireball = new GolemFireball(serverLevel, this, direction);
		fireball.setPos(origin);
		serverLevel.addFreshEntity(fireball);
	}

	private void faceTarget(LivingEntity target) {
		Vec3 direction = target.position().subtract(position());
		if (direction.horizontalDistanceSqr() <= 1.0E-4D) {
			return;
		}
		float yaw = (float)(Mth.atan2(direction.z, direction.x) * 180.0D / Math.PI) - 90.0F;
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
	}

	private void emitAmbientParticles(ServerLevel serverLevel) {
		serverLevel.sendParticles(
			ParticleTypes.CAMPFIRE_COSY_SMOKE,
			getX(), getY() + 3.05D, getZ(),
			1, 0.12D, 0.05D, 0.12D, 0.01D
		);
		serverLevel.sendParticles(
			ParticleTypes.FLAME,
			getX(), getY() + 1.5D, getZ(),
			1, 0.25D, 0.35D, 0.25D, 0.01D
		);
	}

	private void triggerOverchargeExplosion() {
		if (!(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.5F, 0.8F);
		spawnExplosionParticles(serverLevel, OVERCHARGE_EXPLOSION_RADIUS, 120);
		AABB area = getBoundingBox().inflate(OVERCHARGE_EXPLOSION_RADIUS);
		for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, area, entity -> entity != this && entity.isAlive())) {
			Vec3 offset = target.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
			double distance = offset.length();
			if (distance > OVERCHARGE_EXPLOSION_RADIUS) {
				continue;
			}
			float damage = (float)(OVERCHARGE_MAX_DAMAGE * (1.0D - distance / OVERCHARGE_EXPLOSION_RADIUS));
			if (damage <= 0.0F) {
				continue;
			}
			target.hurt(serverLevel.damageSources().mobAttack(this), damage);
			if (distance > 1.0E-4D) {
				Vec3 knockback = offset.scale((1.0D - distance / OVERCHARGE_EXPLOSION_RADIUS) * 1.4D / distance);
				target.push(knockback.x, 0.35D, knockback.z);
			}
		}
	}

	private void triggerDeathExplosion() {
		if (deathExplosionTriggered || !(level() instanceof ServerLevel serverLevel)) {
			return;
		}
		deathExplosionTriggered = true;
		List<ItemEntity> protectedDrops = new ArrayList<>(serverLevel.getEntitiesOfClass(
			ItemEntity.class,
			getBoundingBox().inflate(CREEPER_EXPLOSION_POWER * 2.0F),
			Entity::isAlive
		));
		for (ItemEntity drop : protectedDrops) {
			drop.setInvulnerable(true);
		}
		serverLevel.explode(this, getX(), getY() + 1.0D, getZ(), CREEPER_EXPLOSION_POWER, false, Level.ExplosionInteraction.MOB);
		for (ItemEntity drop : protectedDrops) {
			drop.setInvulnerable(false);
		}
		spawnExplosionParticles(serverLevel, CREEPER_EXPLOSION_POWER * 2.0D, 100);
	}

	private void spawnExplosionParticles(ServerLevel serverLevel, double radius, int count) {
		serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1.5D, getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
		for (int particle = 0; particle < count; particle++) {
			double angle = random.nextDouble() * Math.PI * 2.0D;
			double distance = Math.sqrt(random.nextDouble()) * radius;
			serverLevel.sendParticles(
				ParticleTypes.EXPLOSION,
				getX() + Math.cos(angle) * distance,
				getY() + random.nextDouble() * 3.0D,
				getZ() + Math.sin(angle) * distance,
				1, 0.0D, 0.0D, 0.0D, 0.0D
			);
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.IRON_GOLEM_STEP;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, state ->
			state.setAndContinue(walkAnimation.isMoving() && !isBusy() ? WALK_ANIMATION : IDLE_ANIMATION)
		)
			.triggerableAnim("fireball", FIREBALL_ANIMATION)
			.triggerableAnim("overcharge", OVERCHARGE_ANIMATION)
			.setAnimationSpeedHandler(golem -> golem.getStageSpeedMultiplier()));
		controllers.add(new AnimationController<>(this, "death", 0, state -> PlayState.STOP)
			.triggerableAnim("death", DEATH_ANIMATION));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}

	private static final class OverchargedGolemRangedGoal extends Goal {
		private static final double RETREAT_DISTANCE_SQR = 64.0D;
		private static final double APPROACH_DISTANCE_SQR = 196.0D;
		private final OverchargedGolemEntity golem;

		private OverchargedGolemRangedGoal(OverchargedGolemEntity golem) {
			this.golem = golem;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = golem.getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public void tick() {
			LivingEntity target = golem.getTarget();
			if (target == null || golem.isBusy()) {
				golem.getNavigation().stop();
				return;
			}

			double distanceSqr = golem.distanceToSqr(target);
			if (distanceSqr < RETREAT_DISTANCE_SQR) {
				Vec3 retreatDirection = golem.position().subtract(target.position()).normalize();
				if (retreatDirection.horizontalDistanceSqr() > 1.0E-4D) {
					golem.getNavigation().moveTo(
						golem.getX() + retreatDirection.x * 8.0D,
						golem.getY(),
						golem.getZ() + retreatDirection.z * 8.0D,
						golem.getStageSpeedMultiplier()
					);
				}
			} else if (distanceSqr > APPROACH_DISTANCE_SQR) {
				golem.getNavigation().moveTo(target, golem.getStageSpeedMultiplier());
			} else {
				golem.getNavigation().stop();
			}

			if (distanceSqr <= APPROACH_DISTANCE_SQR && golem.getSensing().hasLineOfSight(target)) {
				golem.beginFireballAttack();
			}
		}
	}
}
