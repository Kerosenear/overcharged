package name.modid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.structures.RuinedPortalPiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(RuinedPortalPiece.class)
public class RuinedPortalPieceMixin {
	private static final float NETHER_WART_CHANCE = 0.8F;
	private static final int PORTAL_SCAN_RADIUS = 8;

	@Inject(method = "postProcess", at = @At("TAIL"))
	private void limitOverworldPortalLava(WorldGenLevel level, StructureManager structureManager, ChunkGenerator chunkGenerator, RandomSource random, BoundingBox chunkBounds, ChunkPos chunkPos, BlockPos pivot, CallbackInfo callbackInfo) {
		RuinedPortalPiece portal = (RuinedPortalPiece) (Object) this;
		BoundingBox portalBounds = portal.getBoundingBox();
		tryPlaceNetherWart(level, portalBounds, chunkBounds, random);

		if (level.getLevel().dimension() != Level.OVERWORLD
			|| !chunkBounds.isInside(portalBounds.getCenter())) {
			return;
		}

		List<BlockPos> hotBlocks = findSurfaceHotBlocks(level, portalBounds);
		int targetCount = Math.min(hotBlocks.size(), 3 + random.nextInt(2));

		while (hotBlocks.size() > targetCount) {
			BlockPos removedBlock = hotBlocks.remove(random.nextInt(hotBlocks.size()));
			level.setBlock(removedBlock, Blocks.NETHERRACK.defaultBlockState(), 3);
		}
	}

	private static void tryPlaceNetherWart(WorldGenLevel level, BoundingBox portalBounds, BoundingBox chunkBounds, RandomSource random) {
		if (!chunkBounds.isInside(portalBounds.getCenter()) || random.nextFloat() >= NETHER_WART_CHANCE) {
			return;
		}

		List<BlockPos> supports = new ArrayList<>();
		for (BlockPos position : BlockPos.betweenClosed(
			portalBounds.minX(),
			portalBounds.minY(),
			portalBounds.minZ(),
			portalBounds.maxX(),
			portalBounds.maxY(),
			portalBounds.maxZ()
		)) {
			if ((level.getBlockState(position).is(Blocks.NETHERRACK)
				|| level.getBlockState(position).is(Blocks.MAGMA_BLOCK))
				&& level.isEmptyBlock(position.above())) {
				supports.add(position.immutable());
			}
		}
		if (supports.isEmpty()) {
			return;
		}

		BlockPos support = supports.get(random.nextInt(supports.size()));
		level.setBlock(support, Blocks.SOUL_SAND.defaultBlockState(), 2);
		level.setBlock(support.above(), Blocks.NETHER_WART.defaultBlockState(), 2);
	}

	private static List<BlockPos> findSurfaceHotBlocks(WorldGenLevel level, BoundingBox bounds) {
		BlockPos center = bounds.getCenter();
		List<BlockPos> hotBlocks = new ArrayList<>();
		for (BlockPos position : BlockPos.betweenClosed(
			center.getX() - PORTAL_SCAN_RADIUS,
			bounds.minY() - 3,
			center.getZ() - PORTAL_SCAN_RADIUS,
			center.getX() + PORTAL_SCAN_RADIUS,
			bounds.maxY() + 2,
			center.getZ() + PORTAL_SCAN_RADIUS
		)) {
			if (level.getBlockState(position).is(Blocks.MAGMA_BLOCK)
				|| level.getFluidState(position).is(FluidTags.LAVA)) {
				hotBlocks.add(position.immutable());
			}
		}
		return hotBlocks;
	}
}
