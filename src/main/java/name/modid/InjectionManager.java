package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class InjectionManager {
	private static final int IRON_INGOT = 1;
	private static final int GUNPOWDER = 1 << 1;
	private static final int EYE_OF_THE_STORM = 1 << 2;
	private static final int STORM_INJECTION = IRON_INGOT | GUNPOWDER | EYE_OF_THE_STORM;
	private static final Map<ServerLevel, Map<BlockPos, InjectionContents>> INGREDIENTS = new HashMap<>();
	private static final Map<ServerLevel, Long> PENDING_STORM_DAYS = new HashMap<>();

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
		if (updatedContents.ingredientMask() != STORM_INJECTION) {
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
		PENDING_STORM_DAYS.put(overworld, overworld.getDayTime() / 24000L + 1L);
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
		Long stormDay = PENDING_STORM_DAYS.get(overworld);
		if (stormDay == null) {
			return;
		}

		long currentDay = overworld.getDayTime() / 24000L;
		if (currentDay < stormDay) {
			return;
		}
		if (currentDay == stormDay) {
			overworld.setWeatherParameters(0, 20, true, true);
			return;
		}

		overworld.setWeatherParameters(6000, 0, false, false);
		PENDING_STORM_DAYS.remove(overworld);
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
		return 0;
	}

	private record InjectionContents(int ingredientMask, int itemCount) {
	}
}
