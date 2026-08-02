package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Set;

public class CopycatDustBlockItem extends BlockItem {
	private static final Set<Block> UNSUITABLE_BLOCKS = Set.of(
		Blocks.CRAFTING_TABLE,
		Blocks.STONECUTTER,
		Blocks.LOOM,
		Blocks.CARTOGRAPHY_TABLE,
		Blocks.SMITHING_TABLE,
		Blocks.GRINDSTONE,
		Blocks.ANVIL,
		Blocks.CHIPPED_ANVIL,
		Blocks.DAMAGED_ANVIL,
		Blocks.ENCHANTING_TABLE,
		Blocks.NOTE_BLOCK,
		Blocks.REDSTONE_LAMP,
		Blocks.REDSTONE_TORCH,
		Blocks.REDSTONE_WALL_TORCH,
		Blocks.REDSTONE_ORE,
		Blocks.DEEPSLATE_REDSTONE_ORE,
		Blocks.REPEATER,
		Blocks.COMPARATOR,
		Blocks.TARGET,
		Blocks.PISTON,
		Blocks.STICKY_PISTON,
		Blocks.PISTON_HEAD,
		Blocks.MOVING_PISTON,
		Blocks.OBSIDIAN,
		Blocks.CRYING_OBSIDIAN,
		Blocks.END_PORTAL_FRAME,
		Blocks.BARRIER,
		Blocks.LIGHT,
		Blocks.STRUCTURE_BLOCK,
		Blocks.JIGSAW,
		Blocks.COMMAND_BLOCK,
		Blocks.CHAIN_COMMAND_BLOCK,
		Blocks.REPEATING_COMMAND_BLOCK,
		Blocks.SPAWNER
	);
	public CopycatDustBlockItem(Block block, Properties properties) {
		super(block, properties);
	}

	@Override
	public InteractionResult place(BlockPlaceContext context) {
		if (hasUnsuitableSample(context)) {
			return InteractionResult.FAIL;
		}
		BlockState copiedState = getCopiedPlacementState(context);
		InteractionResult result = super.place(context);
		if (result.consumesAction() && copiedState != null) {
			BlockPos position = context.getClickedPos();
			context.getLevel().setBlock(position, copiedState, Block.UPDATE_ALL);
			if (context.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
				CopycatMarkers.mark(serverLevel, position);
			}
		}
		return result;
	}

	private static BlockState getCopiedPlacementState(BlockPlaceContext context) {
		Player player = context.getPlayer();
		if (player == null) {
			return null;
		}
		ItemStack sample = player.getOffhandItem();
		if (!(sample.getItem() instanceof BlockItem blockItem)) {
			return null;
		}
		Block block = blockItem.getBlock();
		BlockState state = block.defaultBlockState();
		if (!isSuitableSample(block, state)) {
			return null;
		}

		BlockPlaceContext sampleContext = new BlockPlaceContext(
			player,
			InteractionHand.OFF_HAND,
			sample,
			new BlockHitResult(
				context.getClickLocation(),
				context.getClickedFace(),
				context.getClickedPos(),
				context.isInside()
			)
		);
		return block.getStateForPlacement(sampleContext);
	}

	private static boolean hasUnsuitableSample(BlockPlaceContext context) {
		Player player = context.getPlayer();
		if (player == null) {
			return false;
		}
		ItemStack sample = player.getOffhandItem();
		if (!(sample.getItem() instanceof BlockItem blockItem)) {
			return false;
		}
		return !isSuitableSample(blockItem.getBlock(), blockItem.getBlock().defaultBlockState());
	}

	private static boolean isSuitableSample(Block block, BlockState state) {
		return block != Overcharged.COPYCAT_DUST_BLOCK
			&& !UNSUITABLE_BLOCKS.contains(block)
			&& !(block instanceof EntityBlock)
			&& !(block instanceof LiquidBlock)
			&& !(block instanceof FallingBlock)
			&& !(block instanceof BaseFireBlock)
			&& !(block instanceof BushBlock)
			&& !(block instanceof FenceGateBlock)
			&& !(block instanceof TrapDoorBlock)
			&& !(block instanceof ButtonBlock)
			&& !(block instanceof LeverBlock)
			&& !(block instanceof RailBlock)
			&& !(block instanceof DiodeBlock)
			&& !(block instanceof ObserverBlock)
			&& !(block instanceof RedStoneWireBlock)
			&& !(block instanceof DaylightDetectorBlock)
			&& !(block instanceof TripWireBlock)
			&& !(block instanceof TripWireHookBlock)
			&& !(block instanceof TntBlock)
			&& !(block instanceof BedBlock)
			&& !(block instanceof CakeBlock)
			&& !(block instanceof RespawnAnchorBlock)
			&& !state.isRandomlyTicking()
			&& !state.isSignalSource()
			&& !state.hasAnalogOutputSignal()
			&& state.getFluidState().isEmpty()
			&& !state.is(BlockTags.DOORS)
			&& !state.is(BlockTags.TRAPDOORS)
			&& !state.is(BlockTags.BUTTONS)
			&& !state.is(BlockTags.PRESSURE_PLATES)
			&& !state.is(BlockTags.RAILS)
			&& !state.is(BlockTags.BEDS)
			&& !state.is(BlockTags.FLOWERS)
			&& !state.is(BlockTags.SAPLINGS)
			&& !state.is(BlockTags.LEAVES)
			&& !state.is(BlockTags.CROPS)
			&& !state.is(BlockTags.CORALS)
			&& !state.is(BlockTags.CANDLES)
			&& !state.is(BlockTags.CANDLE_CAKES)
			&& !state.is(BlockTags.CAMPFIRES)
			&& !state.is(BlockTags.PORTALS)
			&& !state.is(BlockTags.FIRE);
	}
}
