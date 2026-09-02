package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Marker for client rendering; no server-side particle work or persistent FX state. */
public final class NetherCrystalBlockEntity extends BlockEntity {
	public NetherCrystalBlockEntity(BlockPos pos, BlockState state) { super(Overcharged.NETHER_CRYSTAL_BLOCK_ENTITY,pos,state); }
}
