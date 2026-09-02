package name.modid;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Creates short-lived surface wakes in large bodies of water and lava. A bobber
 * must hit the moving head of a wake; the next use of the rod then invokes the
 * normal fishing loot and retrieval animation.
 */
public final class FishingWakeManager {
	private static final int MIN_SURFACE_BLOCKS = 24;
	private static final int MAX_WAKES_PER_LEVEL = 12;
	private static final int AVERAGE_SPAWN_INTERVAL_TICKS = 350;
	private static final Map<ServerLevel, List<Wake>> WAKES = new HashMap<>();

	private FishingWakeManager() {
	}

	public static void tick(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			List<Wake> wakes = WAKES.computeIfAbsent(level, ignored -> new ArrayList<>());
			long gameTime = level.getGameTime();
			for (Wake wake : wakes) {
				wake.advance(level);
			}
			wakes.removeIf(wake -> gameTime >= wake.expiresAt || !isSurface(level, fluidBlockBelow(wake.head()), wake.lava));
			for (ServerPlayer player : level.players()) {
				tickHook(player, wakes);
				trySpawn(level, player, wakes, gameTime);
			}
			if ((gameTime & 1L) == 0L) {
				for (Wake wake : wakes) {
					render(level, wake);
				}
			}
		}
		WAKES.keySet().removeIf(level -> level.getServer() != server);
	}

	private static void tickHook(ServerPlayer player, List<Wake> wakes) {
		FishingHook hook = player.fishing;
		if (hook == null || hook.isRemoved()) {
			return;
		}
		FishingHookState state = (FishingHookState) hook;
		BlockPos hookFluidPos = fluidPositionAt(hook.position(), (ServerLevel) hook.level());
		FluidState hookFluid = hook.level().getFluidState(hookFluidPos);
		boolean hookInWater = hookFluid.is(FluidTags.WATER);
		boolean hookInLava = hookFluid.is(FluidTags.LAVA);
		if ((state.overcharged$isLavaCapable() && hookInWater || !state.overcharged$isLavaCapable() && hookInLava)
			&& state.overcharged$markWrongFluid()) {
			damageRodForWrongFluid(player, state.overcharged$isLavaCapable());
		}
		if (state.overcharged$isLavaCapable()) {
			hook.clearFire();
		}
		if (state.overcharged$hasCaughtWake()) {
			state.overcharged$keepCatchAlive();
			hook.clearFire();
			hook.setDeltaMovement(Vec3.ZERO);
			return;
		}
		state.overcharged$suppressVanillaBite();
		boolean wantsLava = state.overcharged$isLavaCapable();
		Wake best = null;
		double bestDistance = 1.35D * 1.35D;
		for (Wake wake : wakes) {
			if (wake.lava != wantsLava) {
				continue;
			}
			double distance = hook.position().distanceToSqr(wake.head());
			if (distance <= bestDistance) {
				bestDistance = distance;
				best = wake;
			}
		}
		if (best == null) {
			return;
		}
		wakes.remove(best);
		state.overcharged$catchWake();
		hook.setDeltaMovement(Vec3.ZERO);
		levelCatchEffect((ServerLevel) hook.level(), best);
	}

	private static void trySpawn(ServerLevel level, ServerPlayer player, List<Wake> wakes, long gameTime) {
		if (player.isSpectator() || wakes.size() >= MAX_WAKES_PER_LEVEL) {
			return;
		}
		if (level.random.nextInt(AVERAGE_SPAWN_INTERVAL_TICKS) != 0) {
			return;
		}
		Wake wake = findWake(level, player, gameTime);
		if (wake != null && wakes.stream().noneMatch(existing -> existing.head().distanceToSqr(wake.head()) < 64.0D)) {
			wakes.add(wake);
		}
	}

	private static Wake findWake(ServerLevel level, ServerPlayer player, long gameTime) {
		for (int attempt = 0; attempt < 30; attempt++) {
			double spawnAngle = level.random.nextDouble() * Math.PI * 2.0D;
			double spawnRadius = Math.sqrt(level.random.nextDouble()) * 9.5D;
			int x = Mth.floor(player.getX() + Math.cos(spawnAngle) * spawnRadius);
			int z = Mth.floor(player.getZ() + Math.sin(spawnAngle) * spawnRadius);
			for (int yOffset = 7; yOffset >= -10; yOffset--) {
				BlockPos pos = new BlockPos(x, Mth.floor(player.getY()) + yOffset, z);
				FluidState fluid = level.getFluidState(pos);
				boolean water = fluid.is(FluidTags.WATER);
				boolean lava = fluid.is(FluidTags.LAVA);
				if ((!water && !lava) || !isSurface(level, pos, lava) || connectedSurfaceSize(level, pos, lava) < MIN_SURFACE_BLOCKS) {
					continue;
				}
				double angle = level.random.nextDouble() * Math.PI * 2.0D;
				double speed = 0.075D + level.random.nextDouble() * 0.075D;
				Vec3 direction = new Vec3(Math.cos(angle) * speed, 0.0D, Math.sin(angle) * speed);
				int lifetime = 100 + level.random.nextInt(301);
				return new Wake(
					new Vec3(x + 0.5D, pos.getY() + fluid.getHeight(level, pos) + 0.03D, z + 0.5D),
					direction,
					gameTime,
					gameTime + lifetime,
					lava,
					level.random.nextDouble() * Math.PI * 2.0D,
					player.getUUID(),
					player.position()
				);
			}
		}
		return null;
	}

	private static int connectedSurfaceSize(ServerLevel level, BlockPos origin, boolean lava) {
		ArrayDeque<BlockPos> open = new ArrayDeque<>();
		java.util.HashSet<BlockPos> visited = new java.util.HashSet<>();
		java.util.HashSet<BlockPos> considered = new java.util.HashSet<>();
		open.add(origin);
		while (!open.isEmpty() && visited.size() < MIN_SURFACE_BLOCKS) {
			BlockPos pos = open.removeFirst();
			if (!considered.add(pos) || !isSurface(level, pos, lava)) {
				continue;
			}
			visited.add(pos);
			open.add(pos.north());
			open.add(pos.south());
			open.add(pos.east());
			open.add(pos.west());
		}
		return visited.size();
	}

	private static boolean isSurface(ServerLevel level, BlockPos pos, boolean lava) {
		FluidState fluid = level.getFluidState(pos);
		return (lava ? fluid.is(FluidTags.LAVA) : fluid.is(FluidTags.WATER))
			&& level.getFluidState(pos.above()).isEmpty();
	}

	private static BlockPos fluidBlockBelow(Vec3 surfacePosition) {
		return BlockPos.containing(surfacePosition.x, surfacePosition.y - 0.2D, surfacePosition.z);
	}

	private static BlockPos fluidPositionAt(Vec3 position, ServerLevel level) {
		BlockPos current = BlockPos.containing(position);
		if (!level.getFluidState(current).isEmpty()) {
			return current;
		}
		BlockPos below = current.below();
		FluidState fluidBelow = level.getFluidState(below);
		if (fluidBelow.isEmpty()) {
			return current;
		}
		double surfaceY = below.getY() + fluidBelow.getHeight(level, below);
		return position.y <= surfaceY + 0.15D ? below : current;
	}

	private static void damageRodForWrongFluid(ServerPlayer player, boolean blazeRod) {
		Item expectedRod = blazeRod ? Overcharged.BLAZE_FISHING_ROD : Items.FISHING_ROD;
		InteractionHand hand;
		ItemStack rod;
		if (player.getMainHandItem().is(expectedRod)) {
			hand = InteractionHand.MAIN_HAND;
			rod = player.getMainHandItem();
		} else if (player.getOffhandItem().is(expectedRod)) {
			hand = InteractionHand.OFF_HAND;
			rod = player.getOffhandItem();
		} else {
			return;
		}
		rod.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
	}

	private static void render(ServerLevel level, Wake wake) {
		Vec3 head = wake.head();
		Vec3 back = wake.direction.normalize().scale(-0.34D);
		for (int segment = 0; segment < 10; segment++) {
			Vec3 point = head.add(back.scale(segment));
			double side = Math.sin((level.getGameTime() + segment * 3L) * 0.32D) * 0.06D;
			Vec3 perpendicular = new Vec3(-back.z, 0.0D, back.x).normalize().scale(side);
			point = point.add(perpendicular);
			if (wake.lava) {
				level.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.28F, 0.02F), 1.15F), point.x, point.y, point.z, 3, 0.025D, 0.01D, 0.025D, 0.0D);
			} else {
				level.sendParticles(ParticleTypes.SPLASH, point.x, point.y, point.z, 3, 0.03D, 0.01D, 0.03D, 0.01D);
			}
		}
		if (wake.lava && level.random.nextInt(4) == 0) {
			level.sendParticles(ParticleTypes.LAVA, head.x, head.y, head.z, 1, 0.04D, 0.01D, 0.04D, 0.0D);
		}
	}

	private static void levelCatchEffect(ServerLevel level, Wake wake) {
		Vec3 head = wake.head();
		level.sendParticles(wake.lava ? ParticleTypes.LAVA : ParticleTypes.SPLASH, head.x, head.y, head.z, 18, 0.35D, 0.12D, 0.35D, 0.12D);
		level.playSound(null, head.x, head.y, head.z, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 1.0F, wake.lava ? 0.65F : 1.0F);
	}

	private static final class Wake {
		private Vec3 position;
		private Vec3 direction;
		private final long expiresAt;
		private final boolean lava;
		private double meanderPhase;
		private final UUID ownerId;
		private Vec3 ownerPosition;

		private Wake(
			Vec3 position,
			Vec3 direction,
			long createdAt,
			long expiresAt,
			boolean lava,
			double meanderPhase,
			UUID ownerId,
			Vec3 ownerPosition
		) {
			this.position = position;
			this.direction = direction;
			this.expiresAt = expiresAt;
			this.lava = lava;
			this.meanderPhase = meanderPhase;
			this.ownerId = ownerId;
			this.ownerPosition = ownerPosition;
		}

		private void advance(ServerLevel level) {
			ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
			if (owner != null && owner.level() == level) {
				ownerPosition = owner.position();
			}
			meanderPhase += 0.04D;
			double turn = Math.sin(meanderPhase) * 0.003D;
			double cos = Math.cos(turn);
			double sin = Math.sin(turn);
			direction = new Vec3(direction.x * cos - direction.z * sin, 0.0D, direction.x * sin + direction.z * cos);
			double offsetX = ownerPosition.x - position.x;
			double offsetZ = ownerPosition.z - position.z;
			if (offsetX * offsetX + offsetZ * offsetZ > 100.0D) {
				double currentAngle = Math.atan2(direction.z, direction.x);
				double targetAngle = Math.atan2(offsetZ, offsetX);
				double angleDifference = Math.atan2(Math.sin(targetAngle - currentAngle), Math.cos(targetAngle - currentAngle));
				double returnTurn = Mth.clamp(angleDifference, -0.12D, 0.12D);
				double speed = direction.horizontalDistance();
				direction = new Vec3(Math.cos(currentAngle + returnTurn) * speed, 0.0D, Math.sin(currentAngle + returnTurn) * speed);
			}
			Vec3 next = position.add(direction);
			if (!isSurface(level, fluidBlockBelow(next), lava)) {
				direction = direction.scale(-1.0D);
				next = position.add(direction);
			}
			position = next;
		}

		private Vec3 head() {
			return position;
		}
	}
}
