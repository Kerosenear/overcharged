package name.modid;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

public class PotionTrapBlock extends BaseEntityBlock {
	private static final MapCodec<PotionTrapBlock> CODEC = simpleCodec(PotionTrapBlock::new);
	private static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 3.0D, 16.0D);

	public PotionTrapBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos position, BlockState state) {
		return new PotionTrapBlockEntity(position, state);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return context.getClickedFace().getAxis().isVertical() && context.getClickedFace().getStepY() > 0
			? defaultBlockState()
			: null;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos position, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos position, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	public void setPlacedBy(Level level, BlockPos position, BlockState state, LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, position, state, placer, stack);
		if (level.getBlockEntity(position) instanceof PotionTrapBlockEntity trap) {
			trap.setOwner(placer.getUUID());
			PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
			if (contents != null) {
				trap.arm(contents);
			}
		}
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
		Level level,
		BlockState state,
		BlockEntityType<T> type
	) {
		return level.isClientSide
			? null
			: createTickerHelper(type, Overcharged.POTION_TRAP_BLOCK_ENTITY, PotionTrapBlockEntity::serverTick);
	}

	@Override
	protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
		return List.of();
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos position, BlockState state, Player player) {
		if (!level.isClientSide) {
			ItemStack drop = new ItemStack(Overcharged.POTION_TRAP);
			if (level.getBlockEntity(position) instanceof PotionTrapBlockEntity trap && trap.isArmed()) {
				drop.set(DataComponents.POTION_CONTENTS, trap.getPotionContents());
			}
			Block.popResource(level, position, drop);
		}
		return super.playerWillDestroy(level, position, state, player);
	}
}
