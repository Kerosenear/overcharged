package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;

public class ObsidianBoxPiece extends TemplateStructurePiece {
	private static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "obsidian_box");
	private static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(
		Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "chests/obsidian_box")
	);

	public ObsidianBoxPiece(StructureTemplateManager templateManager, BlockPos position) {
		super(Overcharged.OBSIDIAN_BOX_PIECE_TYPE, 0, templateManager, TEMPLATE, TEMPLATE.toString(), settings(), position);
	}

	public ObsidianBoxPiece(StructureTemplateManager templateManager, CompoundTag tag) {
		super(Overcharged.OBSIDIAN_BOX_PIECE_TYPE, tag, templateManager, ignored -> settings());
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
	}

	@Override
	protected void handleDataMarker(String metadata, BlockPos position, ServerLevelAccessor level, RandomSource random, BoundingBox boundingBox) {
	}

	@Override
	public void postProcess(
		WorldGenLevel level, StructureManager structureManager, ChunkGenerator chunkGenerator, RandomSource random,
		BoundingBox boundingBox, ChunkPos chunkPosition, BlockPos pivot
	) {
		EclogiteWorldgen.beginStructurePlacement();
		try {
			super.postProcess(level, structureManager, chunkGenerator, random, boundingBox, chunkPosition, pivot);
		} finally {
			EclogiteWorldgen.endStructurePlacement();
		}
		for (BlockPos position : BlockPos.betweenClosed(
			boundingBox.minX(), boundingBox.minY(), boundingBox.minZ(), boundingBox.maxX(), boundingBox.maxY(), boundingBox.maxZ()
		)) {
			if (level.getBlockState(position).is(Blocks.CHEST)
				&& level.getBlockEntity(position) instanceof RandomizableContainerBlockEntity chest) {
				chest.setLootTable(CHEST_LOOT, random.nextLong());
			}
		}
	}

	private static StructurePlaceSettings settings() {
		return new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
	}
}
