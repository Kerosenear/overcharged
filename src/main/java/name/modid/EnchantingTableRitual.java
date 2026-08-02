package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

public final class EnchantingTableRitual {
	private static final int HORIZONTAL_SEARCH_RADIUS = 3;
	private static final int VERTICAL_SEARCH_RADIUS = 2;

	private EnchantingTableRitual() {
	}

	public static boolean tryActivate(ItemEntity bookEntity) {
		if (!(bookEntity.level() instanceof ServerLevel level) || !bookEntity.getItem().is(Items.BOOK)) {
			return false;
		}

		RitualStructure structure = findStructure(level, bookEntity.blockPosition());
		if (structure == null) {
			return false;
		}

		for (BlockPos position : structure.blocks()) {
			level.removeBlock(position, false);
		}

		ItemStack books = bookEntity.getItem();
		books.shrink(1);
		if (books.isEmpty()) {
			bookEntity.discard();
		} else {
			bookEntity.setItem(books);
		}

		BlockPos center = structure.center();
		ItemEntity enchantingTable = new ItemEntity(
			level,
			center.getX() + 0.5D,
			center.getY() + 1.25D,
			center.getZ() + 0.5D,
			new ItemStack(Overcharged.UNSTABLE_ENCHANTING_TABLE_ITEM)
		);
		enchantingTable.setDefaultPickUpDelay();
		level.addFreshEntity(enchantingTable);
		return true;
	}

	private static RitualStructure findStructure(ServerLevel level, BlockPos bookPosition) {
		BlockPos min = bookPosition.offset(-HORIZONTAL_SEARCH_RADIUS, -VERTICAL_SEARCH_RADIUS, -HORIZONTAL_SEARCH_RADIUS);
		BlockPos max = bookPosition.offset(HORIZONTAL_SEARCH_RADIUS, VERTICAL_SEARCH_RADIUS, HORIZONTAL_SEARCH_RADIUS);

		for (BlockPos candidate : BlockPos.betweenClosed(min, max)) {
			BlockPos center = candidate.immutable();
			RitualStructure xAxisStructure = matchStructure(level, center, Direction.EAST, Direction.WEST);
			if (xAxisStructure != null) {
				return xAxisStructure;
			}

			RitualStructure zAxisStructure = matchStructure(level, center, Direction.SOUTH, Direction.NORTH);
			if (zAxisStructure != null) {
				return zAxisStructure;
			}
		}

		return null;
	}

	private static RitualStructure matchStructure(ServerLevel level, BlockPos center, Direction positiveDirection, Direction negativeDirection) {
		BlockPos positiveObsidian = center.relative(positiveDirection);
		BlockPos negativeObsidian = center.relative(negativeDirection);
		BlockPos upperObsidian = center.above();
		if (!level.getBlockState(center).is(Blocks.OBSIDIAN)
			|| !level.getBlockState(positiveObsidian).is(Blocks.OBSIDIAN)
			|| !level.getBlockState(negativeObsidian).is(Blocks.OBSIDIAN)
			|| !level.getBlockState(upperObsidian).is(Blocks.OBSIDIAN)) {
			return null;
		}

		return new RitualStructure(center, List.of(
			center,
			positiveObsidian,
			negativeObsidian,
			upperObsidian
		));
	}

	private record RitualStructure(BlockPos center, List<BlockPos> blocks) {
	}
}
