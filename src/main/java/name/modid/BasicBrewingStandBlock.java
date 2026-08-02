package name.modid;

import name.modid.mixin.BrewingStandBlockEntityAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class BasicBrewingStandBlock extends BrewingStandBlock {
	public BasicBrewingStandBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(
		BlockState state,
		Level level,
		BlockPos position,
		Player player,
		BlockHitResult hitResult
	) {
		if (level.isClientSide) {
			return InteractionResult.SUCCESS;
		}

		BlockEntity blockEntity = level.getBlockEntity(position);
		if (blockEntity instanceof BrewingStandBlockEntity brewingStand) {
			BrewingStandBlockEntityAccessor accessor = (BrewingStandBlockEntityAccessor) brewingStand;
			player.openMenu(new SimpleMenuProvider(
				(containerId, inventory, menuPlayer) -> new BrewingStandMenu(
					containerId,
					inventory,
					brewingStand,
					accessor.overcharged$getDataAccess()
				),
				Component.translatable("container.overcharged.basic_brewing_stand")
			));
			player.awardStat(Stats.INTERACT_WITH_BREWINGSTAND);
		}
		return InteractionResult.CONSUME;
	}
}
