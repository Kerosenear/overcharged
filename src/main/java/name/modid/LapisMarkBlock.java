package name.modid;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Comparator;
import java.util.Set;

public class LapisMarkBlock extends Block {
	public static final MapCodec<LapisMarkBlock> CODEC = simpleCodec(LapisMarkBlock::new);
	public static final DirectionProperty FACING = BlockStateProperties.FACING;
	private static final int SEARCH_RADIUS = 20;
	private static final Set<Block> FORBIDDEN_BLOCKS = Set.of(
		Blocks.BEDROCK,
		Blocks.END_PORTAL,
		Blocks.END_GATEWAY,
		Blocks.NETHER_PORTAL,
		Blocks.BARRIER,
		Blocks.STRUCTURE_VOID,
		Blocks.STRUCTURE_BLOCK,
		Blocks.JIGSAW,
		Blocks.COMMAND_BLOCK,
		Blocks.CHAIN_COMMAND_BLOCK,
		Blocks.REPEATING_COMMAND_BLOCK
	);
	private static final VoxelShape FLOOR_SHAPE = box(0.0D, 0.0D, 0.0D, 16.0D, 1.0D, 16.0D);
	private static final VoxelShape CEILING_SHAPE = box(0.0D, 15.0D, 0.0D, 16.0D, 16.0D, 16.0D);
	private static final VoxelShape NORTH_SHAPE = box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 1.0D);
	private static final VoxelShape SOUTH_SHAPE = box(0.0D, 0.0D, 15.0D, 16.0D, 16.0D, 16.0D);
	private static final VoxelShape WEST_SHAPE = box(0.0D, 0.0D, 0.0D, 1.0D, 16.0D, 16.0D);
	private static final VoxelShape EAST_SHAPE = box(15.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);

	public LapisMarkBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public MapCodec<LapisMarkBlock> codec() {
		return CODEC;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction supportDirection = context.getClickedFace().getOpposite();
		BlockState state = defaultBlockState().setValue(FACING, supportDirection);
		return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
	}

	@Override
	protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos position) {
		Direction supportDirection = state.getValue(FACING);
		BlockPos supportPosition = position.relative(supportDirection);
		if (isAlwaysTakeable(level.getBlockState(supportPosition).getBlock())) {
			return true;
		}
		return Block.canSupportCenter(level, supportPosition, supportDirection.getOpposite());
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos position, BlockPos neighborPosition) {
		if (direction == state.getValue(FACING) && !state.canSurvive(level, position)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, direction, neighborState, level, position, neighborPosition);
	}

	@Override
	protected void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos position, BlockState oldState, boolean movedByPiston) {
		if (!level.isClientSide) {
			level.scheduleTick(position, this, 1);
		}
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos position, RandomSource random) {
		EnderMan enderman = findNearestEnderman(level, position);
		if (enderman == null) {
			level.scheduleTick(position, this, 20);
			return;
		}

		((LapisMarkDirectedEnderman) enderman).overcharged$followLapisMark(position);
		enderman.getNavigation().moveTo(position.getX() + 0.5D, position.getY() + 0.5D, position.getZ() + 0.5D, 1.15D);
		enderman.getLookControl().setLookAt(position.getX() + 0.5D, position.getY() + 0.5D, position.getZ() + 0.5D);
		if (enderman.distanceToSqr(position.getX() + 0.5D, position.getY() + 0.5D, position.getZ() + 0.5D) <= 6.25D) {
			interactWithMark(level, position, state, enderman);
			return;
		}

		level.scheduleTick(position, this, 5);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos position, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case DOWN -> FLOOR_SHAPE;
			case UP -> CEILING_SHAPE;
			case NORTH -> NORTH_SHAPE;
			case SOUTH -> SOUTH_SHAPE;
			case WEST -> WEST_SHAPE;
			case EAST -> EAST_SHAPE;
		};
	}

	private static EnderMan findNearestEnderman(ServerLevel level, BlockPos position) {
		AABB searchArea = new AABB(position).inflate(SEARCH_RADIUS);
		return level.getEntitiesOfClass(EnderMan.class, searchArea, EnderMan::isAlive)
			.stream()
			.min(Comparator.comparingDouble(enderman -> enderman.distanceToSqr(position.getCenter())))
			.orElse(null);
	}

	private static void interactWithMark(ServerLevel level, BlockPos markPosition, BlockState markState, EnderMan enderman) {
		CarriedBlockEntityDataHolder dataHolder = (CarriedBlockEntityDataHolder) enderman;
		BlockState carriedBlock = enderman.getCarriedBlock();
		if (carriedBlock != null) {
			if (level.setBlock(markPosition, carriedBlock, 3)) {
				restoreBlockEntityData(level, markPosition, dataHolder.overcharged$getCarriedBlockEntityData());
				dataHolder.overcharged$setCarriedBlockEntityData(null);
				enderman.setCarriedBlock(null);
			}
			((LapisMarkDirectedEnderman) enderman).overcharged$stopFollowingLapisMark();
			return;
		}

		BlockPos supportPosition = markPosition.relative(markState.getValue(FACING));
		BlockState supportState = level.getBlockState(supportPosition);
		if (canEndermanTake(level, supportPosition, supportState)) {
			BlockEntity blockEntity = level.getBlockEntity(supportPosition);
			CompoundTag blockEntityData = blockEntity == null
				? null
				: blockEntity.saveWithFullMetadata(level.registryAccess());
			dataHolder.overcharged$setCarriedBlockEntityData(blockEntityData);
			enderman.setCarriedBlock(supportState);
			level.removeBlock(supportPosition, false);
		}
		level.removeBlock(markPosition, false);
		((LapisMarkDirectedEnderman) enderman).overcharged$stopFollowingLapisMark();
	}

	private static void restoreBlockEntityData(ServerLevel level, BlockPos position, CompoundTag data) {
		if (data == null) {
			return;
		}

		BlockEntity blockEntity = level.getBlockEntity(position);
		if (blockEntity != null) {
			blockEntity.loadWithComponents(data, level.registryAccess());
			blockEntity.setChanged();
		}
	}

	private static boolean canEndermanTake(ServerLevel level, BlockPos position, BlockState state) {
		Block block = state.getBlock();
		if (isAlwaysTakeable(block)) {
			return true;
		}
		if (state.isAir()
			|| FORBIDDEN_BLOCKS.contains(block)
			|| level.getBlockEntity(position) != null
			|| state.getDestroySpeed(level, position) < 0.0F
			|| state.getRenderShape() != RenderShape.MODEL) {
			return false;
		}

		FluidState fluidState = state.getFluidState();
		return fluidState.isEmpty() && state.isCollisionShapeFullBlock(level, position);
	}

	private static boolean isAlwaysTakeable(Block block) {
		return block == Blocks.DRAGON_EGG
			|| block == Blocks.SPAWNER
			|| block == Blocks.OBSIDIAN
			|| block == Blocks.CRYING_OBSIDIAN
			|| block == Blocks.DRIPSTONE_BLOCK
			|| block == Blocks.POINTED_DRIPSTONE
			|| block == Blocks.END_PORTAL_FRAME
			|| block == Blocks.CAMPFIRE
			|| block == Blocks.SOUL_CAMPFIRE;
	}
}
