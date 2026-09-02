package name.modid;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Bedrock-like placement block. No recipe, drops, ticker or interaction yet. */
public final class NetherCrystalBlock extends BaseEntityBlock {
	private static final MapCodec<NetherCrystalBlock> CODEC = simpleCodec(NetherCrystalBlock::new);
	public NetherCrystalBlock(BlockBehaviour.Properties properties) { super(properties); }
	@Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
	@Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new NetherCrystalBlockEntity(pos,state); }
	@Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
}
