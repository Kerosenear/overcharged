package name.modid;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;

public class PowderExtractorBlock extends BaseEntityBlock implements EntityBlock {
	private static final MapCodec<PowderExtractorBlock> CODEC = simpleCodec(PowderExtractorBlock::new);

	public PowderExtractorBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos position, Player player, BlockHitResult hitResult) {
		if (!level.isClientSide && level.getBlockEntity(position) instanceof PowderExtractorBlockEntity extractor) {
			((ServerPlayer) player).openMenu(extractor);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos position, BlockState state) {
		return new PowderExtractorBlockEntity(position, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
		Level level, BlockState state, BlockEntityType<T> type
	) {
		return level.isClientSide ? null : createTickerHelper(type, Overcharged.POWDER_EXTRACTOR_BLOCK_ENTITY, PowderExtractorBlockEntity::serverTick);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos position, BlockState newState, boolean moved) {
		if (!state.is(newState.getBlock()) && level.getBlockEntity(position) instanceof PowderExtractorBlockEntity extractor) {
			extractor.dropContents();
		}
		super.onRemove(state, level, position, newState, moved);
	}

}
