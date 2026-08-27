package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.AlwaysTrueTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.ProcessorRule;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.List;

/** A single fixed-grid labyrinth fragment. */
public final class NetherMegaPiece extends TemplateStructurePiece {
	private static final String ROTATION_TAG = "MegaRotation";
	private static final String SUPPORT_TAG = "MegaSupport";
	private final Rotation rotation;
	private final NetherMegaSupports.Spec support;

	public NetherMegaPiece(
		StructureTemplateManager templateManager,
		ResourceLocation template,
		BlockPos position,
		Rotation rotation
	) {
		this(templateManager, template, position, rotation, null);
	}

	NetherMegaPiece(StructureTemplateManager manager, ResourceLocation template, BlockPos cell, NetherMegaSupports.Spec support) {
		this(manager, template, cell, Rotation.NONE, support);
	}

	private NetherMegaPiece(StructureTemplateManager templateManager, ResourceLocation template, BlockPos position,
		Rotation rotation, NetherMegaSupports.Spec support) {
		super(
			Overcharged.NETHER_MEGA_PIECE_TYPE,
			0,
			templateManager,
			template,
			template.toString(),
			support == null ? settings(rotation) : supportSettings(),
			position
		);
		this.rotation = rotation;
		this.support = support;
		if (support != null) installSupports(templateManager, template);
	}

	public NetherMegaPiece(StructureTemplateManager templateManager, CompoundTag tag) {
		super(
			Overcharged.NETHER_MEGA_PIECE_TYPE,
			tag,
			templateManager,
			ignored -> tag.contains(SUPPORT_TAG, 10) ? supportSettings() : settings(rotationFromTag(tag))
		);
		this.rotation = rotationFromTag(tag);
		this.support = tag.contains(SUPPORT_TAG, 10) ? NetherMegaSupports.Spec.load(tag.getCompound(SUPPORT_TAG)) : null;
		if (support != null) installSupports(templateManager, makeTemplateLocation());
	}

	private void installSupports(StructureTemplateManager manager, ResourceLocation id) {
		this.template = NetherMegaSupports.template(manager, id, support);
		this.boundingBox = this.template.getBoundingBox(this.placeSettings, this.templatePosition);
	}

	static StructurePlaceSettings supportSettings() {
		return new StructurePlaceSettings()
			.addProcessor(new RuleProcessor(List.of(new ProcessorRule(AlwaysTrueTest.INSTANCE,
				new BlockMatchTest(Blocks.BEDROCK), Blocks.BEDROCK.defaultBlockState()))))
			.addProcessor(new BlockIgnoreProcessor(List.of(Blocks.STRUCTURE_BLOCK, Blocks.AIR, Blocks.BEDROCK)));
	}

	private static StructurePlaceSettings settings() {
		return new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
	}

	private static StructurePlaceSettings settings(Rotation rotation) {
		return settings().setRotation(rotation);
	}

	private static Rotation rotationFromTag(CompoundTag tag) {
		int ordinal = tag.contains(ROTATION_TAG) ? tag.getInt(ROTATION_TAG) : Rotation.NONE.ordinal();
		Rotation[] rotations = Rotation.values();
		return ordinal >= 0 && ordinal < rotations.length ? rotations[ordinal] : Rotation.NONE;
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		super.addAdditionalSaveData(context, tag);
		tag.putInt(ROTATION_TAG, rotation.ordinal());
		if (support != null) tag.put(SUPPORT_TAG, support.save());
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
		EclogiteWorldgen.beginStructurePlacement();
		try {
			super.postProcess(level, structureManager, chunkGenerator, random, boundingBox, chunkPosition, pivot);
		} finally {
			EclogiteWorldgen.endStructurePlacement();
		}
	}
}
