package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.List;

public class SurfaceStoneDepositPiece extends TemplateStructurePiece {
	private static final String VARIANT_TAG = "Variant";
	private final int variant;
	private final StructureTemplate template;

	public SurfaceStoneDepositPiece(StructureTemplateManager templateManager, BlockPos position, int variant) {
		super(
			Overcharged.SURFACE_STONE_DEPOSIT_PIECE_TYPE,
			0,
			templateManager,
			templateForVariant(variant),
			templateForVariant(variant).toString(),
			settings(),
			position
		);
		this.variant = variant;
		this.template = templateManager.getOrCreate(templateForVariant(variant));
	}

	public SurfaceStoneDepositPiece(StructureTemplateManager templateManager, CompoundTag tag) {
		super(Overcharged.SURFACE_STONE_DEPOSIT_PIECE_TYPE, tag, templateManager, ignored -> settings());
		this.variant = tag.getInt(VARIANT_TAG);
		this.template = templateManager.getOrCreate(templateForVariant(variant));
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
		tag.putInt(VARIANT_TAG, variant);
	}

	@Override
	protected void handleDataMarker(String metadata, BlockPos position, ServerLevelAccessor level, RandomSource random, BoundingBox boundingBox) {
	}

	@Override
	public void postProcess(
		WorldGenLevel level,
		StructureManager structureManager,
		ChunkGenerator chunkGenerator,
		RandomSource random,
		BoundingBox boundingBox,
		ChunkPos chunkPosition,
		BlockPos pivot
	) {
		super.postProcess(level, structureManager, chunkGenerator, random, boundingBox, chunkPosition, pivot);
		RandomSource decorationRandom = RandomSource.create(templatePosition.asLong() ^ (variant * 341873128712L));
		placeScatteredBaseStone(level, decorationRandom, boundingBox);
		placeExposedOre(level, decorationRandom, boundingBox);
	}

	private void placeScatteredBaseStone(WorldGenLevel level, RandomSource random, BoundingBox boundingBox) {
		Vec3i size = template.getSize();
		for (int localX = -1; localX <= size.getX(); localX++) {
			for (int localZ = -1; localZ <= size.getZ(); localZ++) {
				if (localX >= 0 && localX < size.getX() && localZ >= 0 && localZ < size.getZ()) {
					continue;
				}
				if (random.nextFloat() >= 0.32F) {
					continue;
				}
				BlockPos position = templatePosition.offset(localX, 0, localZ);
				if (boundingBox.isInside(position) && level.getBlockState(position).isSolid()) {
					level.setBlock(position, Blocks.STONE.defaultBlockState(), 2);
				}
			}
		}
	}

	private void placeExposedOre(WorldGenLevel level, RandomSource random, BoundingBox boundingBox) {
		Vec3i size = template.getSize();
		List<BlockPos> candidates = new ArrayList<>();
		for (int localX = 0; localX < size.getX(); localX++) {
			for (int localY = 0; localY < size.getY(); localY++) {
				for (int localZ = 0; localZ < size.getZ(); localZ++) {
					BlockPos position = templatePosition.offset(localX, localY, localZ);
					if (isExposedStone(level, position)) {
						candidates.add(position);
					}
				}
			}
		}
		shuffle(candidates, random);
		BlockState ore = random.nextBoolean() ? Blocks.LAPIS_ORE.defaultBlockState() : Blocks.REDSTONE_ORE.defaultBlockState();
		int oreCount = 3 + random.nextInt(3);
		for (int index = 0; index < oreCount && index < candidates.size(); index++) {
			BlockPos position = candidates.get(index);
			if (boundingBox.isInside(position)) {
				level.setBlock(position, ore, 2);
			}
		}
	}

	private static boolean isExposedStone(WorldGenLevel level, BlockPos position) {
		if (!level.getBlockState(position).is(Blocks.STONE)) {
			return false;
		}
		for (Direction direction : Direction.values()) {
			if (level.isEmptyBlock(position.relative(direction))) {
				return true;
			}
		}
		return false;
	}

	private static void shuffle(List<BlockPos> positions, RandomSource random) {
		for (int index = positions.size() - 1; index > 0; index--) {
			int swapIndex = random.nextInt(index + 1);
			BlockPos position = positions.get(index);
			positions.set(index, positions.get(swapIndex));
			positions.set(swapIndex, position);
		}
	}

	private static ResourceLocation templateForVariant(int variant) {
		return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "stone_" + (variant + 1));
	}

	private static StructurePlaceSettings settings() {
		return new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
	}
}
