package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

public class DripstoneLurkerEntity extends Monster implements GeoEntity {
	private static final RawAnimation IDLE_ANIMATION = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation HOP_ANIMATION = RawAnimation.begin().thenPlay("hop");
	private static final RawAnimation ATTACK_ANIMATION = RawAnimation.begin().thenPlay("attack_1");
	private static final RawAnimation DEATH_ANIMATION = RawAnimation.begin().thenPlay("death");
	private static final int DRIPSTONE_SAMPLES = 48;
	private static final int MIN_DRIPSTONE_SAMPLES = 1;
	private static final int MAX_NEARBY_LURKERS = 3;
	private static final double NEARBY_LURKER_RADIUS = 48.0D;
	private static final int LURKER_DEATH_RESPAWN_DELAY_TICKS = 20 * 60 * 8;
	private static final int RESPAWN_COOLDOWN_CHUNK_RADIUS = 2;
	private static final Map<ResourceKey<Level>, Map<Long, Long>> RECENT_DEATH_COOLDOWNS = new HashMap<>();
	private static final int HOP_START_ANIMATION_TICKS = 8;
	private static final double MIN_TARGET_HOP_SPEED = 0.25D;
	private static final double IDLE_HOP_SPEED = 0.45D;
	private static final double MAX_TARGET_HOP_SPEED = 1.65D;
	private static final double MIN_HOP_VERTICAL_SPEED = 0.34D;
	private static final double MAX_HOP_VERTICAL_SPEED = 0.78D;
	private static final double MAX_SHORT_HOP_ANIMATION_SPEED = 2.2D;
	private static final int TARGET_HOP_PAUSE_TICKS = 1;
	private static final int IDLE_HOP_PAUSE_TICKS = 6;
	private static final int IDLE_HOP_PAUSE_VARIATION_TICKS = 13;
	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
	private Vec3 pendingHopVelocity;
	private double pendingHopVerticalSpeed;
	private double hopAnimationSpeed = 1.0D;
	private int hopLaunchTicks = -1;

	public DripstoneLurkerEntity(EntityType<? extends DripstoneLurkerEntity> entityType, Level level) {
		super(entityType, level);
		xpReward = 8;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
			.add(Attributes.MAX_HEALTH, 40.0D)
			.add(Attributes.MOVEMENT_SPEED, 0.25D)
			.add(Attributes.ATTACK_DAMAGE, 5.0D)
			.add(Attributes.FOLLOW_RANGE, 32.0D)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.45D);
	}

	public static boolean checkDripstoneLurkerSpawnRules(
		EntityType<DripstoneLurkerEntity> entityType,
		ServerLevelAccessor level,
		MobSpawnType spawnType,
		BlockPos position,
		RandomSource random
	) {
		if (level.canSeeSky(position)
			|| !Monster.checkMonsterSpawnRules(entityType, level, spawnType, position, random)) {
			return false;
		}
		if (spawnType == MobSpawnType.NATURAL && level instanceof ServerLevel serverLevel
			&& (hasMaximumNearbyLurkers(serverLevel, position) || isNearRecentLurkerDeath(serverLevel, position))) {
			return false;
		}
		if (level.getBiome(position).is(Biomes.DRIPSTONE_CAVES)) {
			return true;
		}

		int dripstoneCount = 0;
		for (int sample = 0; sample < DRIPSTONE_SAMPLES; sample++) {
			BlockPos sampledPosition = position.offset(
				random.nextInt(17) - 8,
				random.nextInt(11) - 5,
				random.nextInt(17) - 8
			);
			BlockState state = level.getBlockState(sampledPosition);
			if (state.is(Blocks.DRIPSTONE_BLOCK) || state.is(Blocks.POINTED_DRIPSTONE)) {
				dripstoneCount++;
				if (dripstoneCount >= MIN_DRIPSTONE_SAMPLES) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean hasMaximumNearbyLurkers(ServerLevel level, BlockPos position) {
		return level.getEntitiesOfClass(
			DripstoneLurkerEntity.class,
			new net.minecraft.world.phys.AABB(position).inflate(NEARBY_LURKER_RADIUS),
			Entity::isAlive
		).size() >= MAX_NEARBY_LURKERS;
	}

	private static boolean isNearRecentLurkerDeath(ServerLevel level, BlockPos position) {
		Map<Long, Long> cooldowns = RECENT_DEATH_COOLDOWNS.get(level.dimension());
		if (cooldowns == null) {
			return false;
		}

		long gameTime = level.getGameTime();
		int chunkX = position.getX() >> 4;
		int chunkZ = position.getZ() >> 4;
		for (int xOffset = -RESPAWN_COOLDOWN_CHUNK_RADIUS; xOffset <= RESPAWN_COOLDOWN_CHUNK_RADIUS; xOffset++) {
			for (int zOffset = -RESPAWN_COOLDOWN_CHUNK_RADIUS; zOffset <= RESPAWN_COOLDOWN_CHUNK_RADIUS; zOffset++) {
				long chunkKey = ChunkPos.asLong(chunkX + xOffset, chunkZ + zOffset);
				Long cooldownEndsAt = cooldowns.get(chunkKey);
				if (cooldownEndsAt == null) {
					continue;
				}
				if (cooldownEndsAt > gameTime) {
					return true;
				}
				cooldowns.remove(chunkKey);
			}
		}
		return false;
	}

	private static void markRecentLurkerDeath(ServerLevel level, BlockPos position) {
		RECENT_DEATH_COOLDOWNS
			.computeIfAbsent(level.dimension(), ignored -> new HashMap<>())
			.put(ChunkPos.asLong(position), level.getGameTime() + LURKER_DEATH_RESPAWN_DELAY_TICKS);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new LurkerHopGoal(this));
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit && !level().isClientSide) {
			triggerAnim("attack", "melee");
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		if (!level().isClientSide && level() instanceof ServerLevel serverLevel) {
			markRecentLurkerDeath(serverLevel, blockPosition());
			triggerAnim("death", "death");
		}
		super.die(source);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(DamageTypeTags.IS_FALL)
			|| !(source.getEntity() instanceof EnderApparitionEntity)
			&& !isNonPhysicalDamage(source)) {
			return false;
		}
		return super.hurt(source, amount);
	}

	@Override
	public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!level().isClientSide && hopLaunchTicks >= 0 && --hopLaunchTicks == 0) {
			Vec3 velocity = pendingHopVelocity;
			pendingHopVelocity = null;
			hopLaunchTicks = -1;
			if (velocity != null) {
				launchHop(velocity);
			}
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
	protected void playStepSound(BlockPos position, BlockState state) {
		playSound(SoundEvents.IRON_GOLEM_STEP, 0.8F, 1.1F);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "movement", 0, state ->
			state.setAndContinue(IDLE_ANIMATION)
		)
			.triggerableAnim("hop", HOP_ANIMATION)
			.setAnimationSpeedHandler(lurker -> lurker.getMovementAnimationSpeed()));
		controllers.add(new AnimationController<>(this, "attack", 0, state -> PlayState.STOP)
			.triggerableAnim("melee", ATTACK_ANIMATION));
		controllers.add(new AnimationController<>(this, "death", 0, state -> PlayState.STOP)
			.triggerableAnim("death", DEATH_ANIMATION));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}

	private boolean isPreparingHop() {
		return hopLaunchTicks >= 0;
	}

	private double getMovementAnimationSpeed() {
		return isPreparingHop() || !onGround() ? hopAnimationSpeed : 1.0D;
	}

	private void prepareHop(Vec3 direction, double horizontalSpeed) {
		Vec3 horizontalDirection = new Vec3(direction.x, 0.0D, direction.z).normalize();
		if (horizontalDirection.lengthSqr() < 1.0E-4D) {
			return;
		}
		double hopScale = Mth.clamp(
			(horizontalSpeed - MIN_TARGET_HOP_SPEED) / (MAX_TARGET_HOP_SPEED - MIN_TARGET_HOP_SPEED),
			0.0D,
			1.0D
		);
		pendingHopVelocity = horizontalDirection.scale(horizontalSpeed);
		pendingHopVerticalSpeed = Mth.lerp(hopScale, MIN_HOP_VERTICAL_SPEED, MAX_HOP_VERTICAL_SPEED);
		if (direction.y > 0.0D) {
			pendingHopVerticalSpeed = Math.max(
				pendingHopVerticalSpeed,
				Math.min(MAX_HOP_VERTICAL_SPEED, 0.42D + direction.y * 0.22D)
			);
		}
		if (hasOneBlockObstacleAhead(horizontalDirection)) {
			pendingHopVerticalSpeed = Math.max(pendingHopVerticalSpeed, 0.55D);
		}
		hopAnimationSpeed = Mth.lerp(hopScale, MAX_SHORT_HOP_ANIMATION_SPEED, 1.0D);
		hopLaunchTicks = Math.max(1, Mth.ceil(HOP_START_ANIMATION_TICKS / hopAnimationSpeed));
		triggerAnim("movement", "hop");
	}

	private void launchHop(Vec3 horizontalVelocity) {
		float yaw = (float)(Mth.atan2(horizontalVelocity.z, horizontalVelocity.x) * 180.0D / Math.PI) - 90.0F;
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
		setDeltaMovement(horizontalVelocity.x, pendingHopVerticalSpeed, horizontalVelocity.z);
		hasImpulse = true;
		playSound(SoundEvents.IRON_GOLEM_STEP, 0.7F, 1.35F);
	}

	private boolean hasOneBlockObstacleAhead(Vec3 horizontalDirection) {
		BlockPos obstaclePosition = BlockPos.containing(
			getX() + horizontalDirection.x * 0.8D,
			getY(),
			getZ() + horizontalDirection.z * 0.8D
		);
		BlockState obstacle = level().getBlockState(obstaclePosition);
		BlockState spaceAbove = level().getBlockState(obstaclePosition.above());
		return !obstacle.getCollisionShape(level(), obstaclePosition).isEmpty()
			&& spaceAbove.getCollisionShape(level(), obstaclePosition.above()).isEmpty();
	}

	private static boolean isNonPhysicalDamage(DamageSource source) {
		Entity directEntity = source.getDirectEntity();
		return source.is(DamageTypeTags.IS_FIRE)
			|| source.is(DamageTypes.MAGIC)
			|| source.is(DamageTypes.INDIRECT_MAGIC)
			|| source.is(DamageTypes.WITHER)
			|| source.is(DamageTypes.DRAGON_BREATH)
			|| source.is(DamageTypes.FREEZE)
			|| directEntity instanceof ThrownPotion
			|| directEntity instanceof AreaEffectCloud
			|| directEntity == null;
	}

	private static final class LurkerHopGoal extends Goal {
		private static final double ATTACK_REACH_SQR = 4.84D;
		private static final double ATTACK_VERTICAL_REACH = 2.5D;
		private final DripstoneLurkerEntity lurker;
		private int hopDelay;
		private int attackCooldown;

		private LurkerHopGoal(DripstoneLurkerEntity lurker) {
			this.lurker = lurker;
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			return true;
		}

		@Override
		public void start() {
			hopDelay = IDLE_HOP_PAUSE_TICKS + lurker.getRandom().nextInt(IDLE_HOP_PAUSE_VARIATION_TICKS);
		}

		@Override
		public void tick() {
			if (attackCooldown > 0) attackCooldown--;
			LivingEntity target = lurker.getTarget();
			if (canAttack(target)) {
				lurker.doHurtTarget(target);
				attackCooldown = 14;
				return;
			}
			if (!lurker.onGround() || lurker.isPreparingHop()) return;

			if (target != null && target.isAlive()) {
				hopDelay = Math.min(hopDelay, TARGET_HOP_PAUSE_TICKS);
			}
			if (hopDelay > 0) {
				hopDelay--;
				return;
			}

			Vec3 direction;
			if (target != null && target.isAlive()) {
				lurker.getLookControl().setLookAt(target, 30.0F, 30.0F);
				direction = target.position().subtract(lurker.position());
			} else {
				double angle = lurker.getRandom().nextDouble() * Math.PI * 2.0D;
				direction = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
			}

			double hopSpeed = target != null && target.isAlive()
				? Mth.clamp(Math.sqrt(direction.horizontalDistanceSqr()) / 8.5D, MIN_TARGET_HOP_SPEED, MAX_TARGET_HOP_SPEED)
				: IDLE_HOP_SPEED;
			lurker.prepareHop(direction, hopSpeed);
			// Without a target it pauses briefly after landing before preparing another hop.
			hopDelay = target != null && target.isAlive()
				? TARGET_HOP_PAUSE_TICKS
				: IDLE_HOP_PAUSE_TICKS + lurker.getRandom().nextInt(IDLE_HOP_PAUSE_VARIATION_TICKS);
		}

		private boolean canAttack(LivingEntity target) {
			if (target == null || !target.isAlive() || attackCooldown > 0) {
				return false;
			}
			Vec3 offset = target.position().subtract(lurker.position());
			return offset.horizontalDistanceSqr() <= ATTACK_REACH_SQR
				&& Math.abs(offset.y) <= ATTACK_VERTICAL_REACH;
		}
	}
}
