package name.modid;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Upward launcher. The moving head is visual; the collision remains one cube. */
public final class NetherPistonBlock extends BaseEntityBlock {
	public static final BooleanProperty READY = BooleanProperty.create("ready");
	private static final MapCodec<NetherPistonBlock> CODEC = simpleCodec(NetherPistonBlock::new);
	public NetherPistonBlock(BlockBehaviour.Properties properties) {
		super(properties); registerDefaultState(stateDefinition.any().setValue(READY,true));
	}
	@Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
	@Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(READY); }
	@Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
	@Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new NetherPistonBlockEntity(pos,state); }
	@Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type,Overcharged.NETHER_PISTON_BLOCK_ENTITY,NetherPistonBlockEntity::tick);
	}
}
