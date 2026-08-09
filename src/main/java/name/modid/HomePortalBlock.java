package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class HomePortalBlock extends Block implements Portal {
	public HomePortalBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos position, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos position, Entity entity) {
		if (!level.isClientSide) {
			entity.setAsInsidePortal(this, position);
		}
	}

	@Override
	public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos position) {
		if (level.dimension() != Level.NETHER) {
			return null;
		}

		ServerLevel overworld = level.getServer().overworld();
		BlockPos destination = HomePortalLinks.getVolcanoDestination(level, position);
		if (destination == null) {
			return null;
		}

		return new DimensionTransition(
			overworld,
			Vec3.atBottomCenterOf(destination),
			Vec3.ZERO,
			entity.getYRot(),
			entity.getXRot(),
			DimensionTransition.PLAY_PORTAL_SOUND
		);
	}
}
