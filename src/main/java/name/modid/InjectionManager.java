package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class InjectionManager {
	private static final int IRON_INGOT = 1;
	private static final int GUNPOWDER = 1 << 1;
	private static final int EYE_OF_THE_STORM = 1 << 2;
	private static final int STORM_INJECTION = IRON_INGOT | GUNPOWDER | EYE_OF_THE_STORM;
	private static final int IGNITER = 1 << 3;
	private static final int TNT = 1 << 4;
	private static final int SHATTERED_PEARL = 1 << 5;
	private static final int ENDERMAN_SURGE_INJECTION = IGNITER | TNT | SHATTERED_PEARL;
	private static final int STRING = 1 << 6;
	private static final int NIGHTFALL = 1 << 7;
	private static final int NIGHTFALL_INJECTION = GUNPOWDER | STRING | NIGHTFALL;
	private static final int TRAPPED_GLEAM = 1 << 8;
	private static final int GLOWSTONE_DUST = 1 << 9;
	private static final int REDSTONE_SHARD = 1 << 10;
	private static final int RAPID_GROWTH_INJECTION = TRAPPED_GLEAM | GLOWSTONE_DUST | REDSTONE_SHARD;
	private static final int SPIDER_EYE = 1 << 11;
	private static final int FERMENTED_SPIDER_EYE = 1 << 12;
	private static final int SPIDER_SURGE_INJECTION = STRING | SPIDER_EYE | FERMENTED_SPIDER_EYE;
	private static final long CUSTOM_DAY_DURATION = 36000L;
	private static final Map<ServerLevel, Map<BlockPos, InjectionContents>> INGREDIENTS = new HashMap<>();
	private static final Map<ServerLevel, PendingInjection> PENDING_INJECTIONS = new HashMap<>();

	private InjectionManager() {
	}

	public static boolean tryInject(ItemEntity itemEntity) {
		if (!(itemEntity.level() instanceof ServerLevel level)) {
			return false;
		}

		BlockPos cauldronPos = itemEntity.blockPosition();
		BlockState cauldronState = level.getBlockState(cauldronPos);
		if (!cauldronState.is(Overcharged.INFUSED_WATER_CAULDRON)) {
			return false;
		}

		int ingredient = ingredientMask(itemEntity.getItem());
		Map<BlockPos, InjectionContents> levelIngredients = INGREDIENTS.computeIfAbsent(level, ignored -> new HashMap<>());
		InjectionContents previousContents = levelIngredients.getOrDefault(cauldronPos, new InjectionContents(0, 0));
		InjectionContents updatedContents = new InjectionContents(
			previousContents.ingredientMask() | ingredient,
			previousContents.itemCount() + 1
		);

		itemEntity.discard();
		level.playSound(null, cauldronPos, SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.BLOCKS, 0.25F, 1.15F);
		if (updatedContents.itemCount() < 3) {
			levelIngredients.put(cauldronPos.immutable(), updatedContents);
			return true;
		}

		levelIngredients.remove(cauldronPos);
		InjectionType injectionType = InjectionType.fromIngredients(updatedContents.ingredientMask());
		if (injectionType == null) {
			level.setBlockAndUpdate(
				cauldronPos,
				Overcharged.SLUDGE_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, cauldronState.getValue(LayeredCauldronBlock.LEVEL))
			);
			level.playSound(null, cauldronPos, SoundEvents.GENERIC_BURN, SoundSource.BLOCKS, 1.4F, 1.0F);
			return true;
		}

		level.setBlockAndUpdate(cauldronPos, Blocks.CAULDRON.defaultBlockState());
		level.playSound(null, cauldronPos, Overcharged.INJECTION_COMPLETE, SoundSource.BLOCKS, 1.5F, 1.0F);
		level.sendParticles(
			Overcharged.INFUSED_WATER_SPARKLE,
			cauldronPos.getX() + 0.5D,
			cauldronPos.getY() + 0.8D,
			cauldronPos.getZ() + 0.5D,
			70,
			0.65D,
			0.8D,
			0.65D,
			0.12D
		);
		ServerLevel overworld = level.getServer().overworld();
		PendingInjection previous = PENDING_INJECTIONS.put(
			overworld,
			new PendingInjection(injectionType, overworld.getDayTime() / 24000L + 1L, -1L, -1)
		);
		if (previous != null) {
			cleanup(overworld, previous);
		}
		return true;
	}

	public static void tick(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			Map<BlockPos, InjectionContents> levelIngredients = INGREDIENTS.get(level);
			if (levelIngredients != null) {
				Iterator<BlockPos> positions = levelIngredients.keySet().iterator();
				while (positions.hasNext()) {
					if (!level.getBlockState(positions.next()).is(Overcharged.INFUSED_WATER_CAULDRON)) {
						positions.remove();
					}
				}
			}
		}

		ServerLevel overworld = server.overworld();
		PendingInjection pendingInjection = PENDING_INJECTIONS.get(overworld);
		if (pendingInjection == null) {
			return;
		}

		long currentDay = overworld.getDayTime() / 24000L;
		if (currentDay < pendingInjection.day()) {
			return;
		}
		if (pendingInjection.type().isCustomDayEffect()) {
			tickCustomDayEffect(overworld, pendingInjection, currentDay);
			return;
		}
		if (currentDay == pendingInjection.day()) {
			if (pendingInjection.type() == InjectionType.STORM) {
				overworld.setWeatherParameters(0, 20, true, true);
			} else if (pendingInjection.type() == InjectionType.ENDERMAN_SURGE) {
				spawnEndermanSurge(overworld);
			} else if (pendingInjection.type() == InjectionType.SPIDER_SURGE) {
				spawnSpiderSurge(overworld);
			}
			return;
		}

		if (pendingInjection.type() == InjectionType.STORM) {
			overworld.setWeatherParameters(6000, 0, false, false);
		}
		PENDING_INJECTIONS.remove(overworld);
	}

	private static int ingredientMask(ItemStack stack) {
		if (stack.is(Items.IRON_INGOT)) {
			return IRON_INGOT;
		}
		if (stack.is(Items.GUNPOWDER)) {
			return GUNPOWDER;
		}
		if (stack.is(Overcharged.EYE_OF_THE_STORM)) {
			return EYE_OF_THE_STORM;
		}
		if (stack.is(Items.FLINT_AND_STEEL) || stack.is(Overcharged.FLINT_AND_STICK)) {
			return IGNITER;
		}
		if (stack.is(Items.TNT)) {
			return TNT;
		}
		if (stack.is(Overcharged.SHATTERED_PEARL)) {
			return SHATTERED_PEARL;
		}
		if (stack.is(Items.STRING)) {
			return STRING;
		}
		if (stack.is(Items.SPIDER_EYE)) {
			return SPIDER_EYE;
		}
		if (stack.is(Items.FERMENTED_SPIDER_EYE)) {
			return FERMENTED_SPIDER_EYE;
		}
		if (stack.is(Overcharged.NIGHTFALL)) {
			return NIGHTFALL;
		}
		if (stack.is(Overcharged.TRAPPED_GLEAM)) {
			return TRAPPED_GLEAM;
		}
		if (stack.is(Items.GLOWSTONE_DUST)) {
			return GLOWSTONE_DUST;
		}
		if (stack.is(Items.REDSTONE)) {
			return REDSTONE_SHARD;
		}
		return 0;
	}

	private static void tickCustomDayEffect(ServerLevel level, PendingInjection pendingInjection, long currentDay) {
		if (currentDay < pendingInjection.day()) {
			return;
		}
		PendingInjection active = pendingInjection;
		if (pendingInjection.startedAt() < 0L) {
			int previousRandomTickSpeed = level.getGameRules().getInt(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING);
			active = pendingInjection.start(level.getGameTime(), previousRandomTickSpeed);
			PENDING_INJECTIONS.put(level, active);
		}
		if (active.type() == InjectionType.NIGHTFALL) {
			level.setDayTime(active.day() * 24000L + 13000L);
		} else if (active.type() == InjectionType.RAPID_GROWTH) {
			level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING).set(2000, level.getServer());
		}
		if (level.getGameTime() - active.startedAt() < CUSTOM_DAY_DURATION) {
			return;
		}
		cleanup(level, active);
		PENDING_INJECTIONS.remove(level);
	}

	private static void cleanup(ServerLevel level, PendingInjection pendingInjection) {
		if (pendingInjection.type() == InjectionType.NIGHTFALL && pendingInjection.startedAt() >= 0L) {
			level.setDayTime((pendingInjection.day() + 1L) * 24000L);
		}
		if (pendingInjection.type() == InjectionType.RAPID_GROWTH && pendingInjection.previousRandomTickSpeed() >= 0) {
			level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING)
				.set(pendingInjection.previousRandomTickSpeed(), level.getServer());
		}
	}

	private static void spawnEndermanSurge(ServerLevel level) {
		if (level.getGameTime() % 80L != 0L) {
			return;
		}

		for (ServerPlayer player : level.players()) {
			if (level.random.nextFloat() > 0.55F
				|| level.getEntitiesOfClass(EnderMan.class, player.getBoundingBox().inflate(64.0D)).size() >= 8) {
				continue;
			}
			spawnEndermanNear(level, player);
		}
	}

	private static void spawnEndermanNear(ServerLevel level, ServerPlayer player) {
		for (int attempt = 0; attempt < 12; attempt++) {
			int xOffset = 24 + level.random.nextInt(25);
			int zOffset = 24 + level.random.nextInt(25);
			if (level.random.nextBoolean()) {
				xOffset = -xOffset;
			}
			if (level.random.nextBoolean()) {
				zOffset = -zOffset;
			}
			int x = player.getBlockX() + xOffset;
			int z = player.getBlockZ() + zOffset;
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos position = new BlockPos(x, y, z);
			if (!level.isEmptyBlock(position)
				|| !level.isEmptyBlock(position.above())
				|| !level.getFluidState(position).isEmpty()
				|| !level.getFluidState(position.below()).isEmpty()
				|| !level.getBlockState(position.below()).isFaceSturdy(level, position.below(), Direction.UP)) {
				continue;
			}

			EnderMan enderman = EntityType.ENDERMAN.create(level);
			if (enderman == null) {
				return;
			}
			enderman.moveTo(position, level.random.nextFloat() * 360.0F, 0.0F);
			enderman.finalizeSpawn(level, level.getCurrentDifficultyAt(position), MobSpawnType.EVENT, null);
			level.addFreshEntity(enderman);
			return;
		}
	}

	private static void spawnSpiderSurge(ServerLevel level) {
		if (level.getGameTime() % 80L != 0L) {
			return;
		}

		for (ServerPlayer player : level.players()) {
			if (level.random.nextFloat() > 0.55F
				|| level.getEntitiesOfClass(Spider.class, player.getBoundingBox().inflate(64.0D)).size() >= 8) {
				continue;
			}
			spawnSpiderNear(level, player);
		}
	}

	private static void spawnSpiderNear(ServerLevel level, ServerPlayer player) {
		for (int attempt = 0; attempt < 12; attempt++) {
			int xOffset = 24 + level.random.nextInt(25);
			int zOffset = 24 + level.random.nextInt(25);
			if (level.random.nextBoolean()) {
				xOffset = -xOffset;
			}
			if (level.random.nextBoolean()) {
				zOffset = -zOffset;
			}
			int x = player.getBlockX() + xOffset;
			int z = player.getBlockZ() + zOffset;
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos position = new BlockPos(x, y, z);
			if (!level.isEmptyBlock(position)
				|| !level.isEmptyBlock(position.above())
				|| !level.getFluidState(position).isEmpty()
				|| !level.getFluidState(position.below()).isEmpty()
				|| !level.getBlockState(position.below()).isFaceSturdy(level, position.below(), Direction.UP)) {
				continue;
			}

			Spider spider = EntityType.SPIDER.create(level);
			if (spider == null) {
				return;
			}
			spider.moveTo(position, level.random.nextFloat() * 360.0F, 0.0F);
			spider.finalizeSpawn(level, level.getCurrentDifficultyAt(position), MobSpawnType.EVENT, null);
			level.addFreshEntity(spider);
			return;
		}
	}

	private record InjectionContents(int ingredientMask, int itemCount) {
	}

	private record PendingInjection(InjectionType type, long day, long startedAt, int previousRandomTickSpeed) {
		private PendingInjection start(long gameTime, int randomTickSpeed) {
			return new PendingInjection(type, day, gameTime, randomTickSpeed);
		}
	}

	private enum InjectionType {
		STORM,
		ENDERMAN_SURGE,
		SPIDER_SURGE,
		NIGHTFALL,
		RAPID_GROWTH;

		private boolean isCustomDayEffect() {
			return this == NIGHTFALL || this == RAPID_GROWTH;
		}

		private static InjectionType fromIngredients(int ingredients) {
			if (ingredients == STORM_INJECTION) {
				return STORM;
			}
			if (ingredients == ENDERMAN_SURGE_INJECTION) {
				return ENDERMAN_SURGE;
			}
			if (ingredients == NIGHTFALL_INJECTION) {
				return NIGHTFALL;
			}
			if (ingredients == RAPID_GROWTH_INJECTION) {
				return RAPID_GROWTH;
			}
			return ingredients == SPIDER_SURGE_INJECTION ? SPIDER_SURGE : null;
		}
	}
}
