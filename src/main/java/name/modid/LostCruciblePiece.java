package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;

public class LostCruciblePiece extends TemplateStructurePiece {
	private static final ResourceLocation TEMPLATE =
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "lost_crucible");
	private static final ResourceKey<LootTable> BARREL_LOOT = ResourceKey.create(
		Registries.LOOT_TABLE,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "chests/lost_crucible")
	);
	private static final String BARREL_Y_TAG = "BarrelY";
	private static final List<BlockPos> MAGMA_OFFSETS = List.of(
		new BlockPos(2, 1, 2),
		new BlockPos(2, 1, 3),
		new BlockPos(2, 1, 4),
		new BlockPos(3, 1, 2),
		new BlockPos(3, 1, 4),
		new BlockPos(4, 1, 2),
		new BlockPos(4, 1, 3),
		new BlockPos(4, 1, 4)
	);
	private final int barrelY;

	public LostCruciblePiece(StructureTemplateManager templateManager, BlockPos position, int barrelY) {
		super(
			Overcharged.LOST_CRUCIBLE_PIECE_TYPE,
			0,
			templateManager,
			TEMPLATE,
			TEMPLATE.toString(),
			makeSettings(),
			position
		);
		this.barrelY = barrelY;
	}

	public LostCruciblePiece(StructureTemplateManager templateManager, CompoundTag tag) {
		super(Overcharged.LOST_CRUCIBLE_PIECE_TYPE, tag, templateManager, location -> makeSettings());
		this.barrelY = tag.getInt(BARREL_Y_TAG);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
		tag.putInt(BARREL_Y_TAG, barrelY);
	}

	@Override
	protected void handleDataMarker(
		String metadata,
		BlockPos position,
		ServerLevelAccessor level,
		RandomSource random,
		BoundingBox boundingBox
	) {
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
		BlockPos originalBarrelPosition = templatePosition;
		BlockPos barrelPosition = new BlockPos(templatePosition.getX(), barrelY, templatePosition.getZ());
		BlockState replacedAtOriginalBarrel = level.getBlockState(originalBarrelPosition);

		super.postProcess(
			level,
			structureManager,
			chunkGenerator,
			random,
			boundingBox,
			chunkPosition,
			pivot
		);

		if (!barrelPosition.equals(originalBarrelPosition)) {
			level.setBlock(originalBarrelPosition, replacedAtOriginalBarrel, 2);
			level.setBlock(
				barrelPosition,
				Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH),
				2
			);
		}
		if (level.getBlockEntity(barrelPosition) instanceof RandomizableContainerBlockEntity barrel) {
			barrel.setLootTable(BARREL_LOOT, random.nextLong());
		}
		trimMagmaBlocks(level, boundingBox);
	}

	private void trimMagmaBlocks(WorldGenLevel level, BoundingBox boundingBox) {
		RandomSource magmaRandom = RandomSource.create(templatePosition.asLong());
		List<BlockPos> shuffledOffsets = new ArrayList<>(MAGMA_OFFSETS);
		for (int index = shuffledOffsets.size() - 1; index > 0; index--) {
			int otherIndex = magmaRandom.nextInt(index + 1);
			BlockPos offset = shuffledOffsets.get(index);
			shuffledOffsets.set(index, shuffledOffsets.get(otherIndex));
			shuffledOffsets.set(otherIndex, offset);
		}

		int keptMagma = 2 + magmaRandom.nextInt(2);
		for (int index = keptMagma; index < shuffledOffsets.size(); index++) {
			BlockPos position = templatePosition.offset(shuffledOffsets.get(index));
			if (boundingBox.isInside(position) && level.getBlockState(position).is(Blocks.MAGMA_BLOCK)) {
				BlockState floorState = level.getBlockState(position.below());
				level.setBlock(position, floorState.isSolid() ? floorState : Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
			}
		}
	}

	private static StructurePlaceSettings makeSettings() {
		return new StructurePlaceSettings()
			.setRotation(Rotation.NONE)
			.setMirror(Mirror.NONE)
			.addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
	}
}
