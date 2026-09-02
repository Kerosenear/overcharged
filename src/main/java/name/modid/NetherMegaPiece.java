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
	private static final String CRACKS_TAG = "MegaCracks";
	private static final String DECOR_TAG = "MegaDecor";
	private final Rotation rotation;
	private final NetherMegaSupports.Spec support;
	private final NetherMegaCracks cracks;
	private final int narrowMask;
	private NetherMegaArchitecture.Spec architecture;
	private NetherMegaDecor.Variant decor;
	private boolean architectureLayer;
	private NetherMegaAssembly.Spec assembly;
	private NetherMegaAssembly.Spec foundationAssembly;
	private NetherMegaLoot.Spec loot;
	private NetherMegaRemnants.Spec remnant;
	private boolean expandedSolidOrigin;
	private int solidOriginPadding;
	private NetherMegaSupports.Spec solidFacade;
	private int solidFacadeSide;
	static NetherMegaPiece solidFacade(StructureTemplateManager manager, BlockPos origin,
		NetherMegaSupports.Spec spec, int side, NetherMegaCracks cracks) {
		var piece = new NetherMegaPiece(manager,NetherMegaSolids.FULL,origin,Rotation.NONE,cracks);
		piece.placeSettings.clearProcessors();
		for (var processor : supportSettings().getProcessors()) piece.placeSettings.addProcessor(processor);
		if (cracks != null) piece.placeSettings.addProcessor(cracks);
		piece.solidFacade = spec; piece.solidFacadeSide = side; piece.installSolidFacade(manager); return piece;
	}
	private void installSolidFacade(StructureTemplateManager manager) {
		this.template = NetherMegaSolids.overflow(NetherMegaSupports.template(manager,NetherMegaSolids.FULL,solidFacade),solidFacadeSide);
		this.placeSettings.addProcessor(new NetherMegaFacadeProtection(0,solidFacade.floorY(),solidFacade.solidMask(),true));
		this.boundingBox = this.template.getBoundingBox(this.placeSettings,this.templatePosition);
	}
	static NetherMegaPiece loot(StructureTemplateManager manager, ResourceLocation layout, BlockPos cell, NetherMegaLoot.Spec spec) {
		var piece = new NetherMegaPiece(manager, layout, cell, Rotation.NONE);
		piece.loot = spec; piece.installLoot(); return piece;
	}
	private void installLoot() {
		this.template = NetherMegaLoot.template(loot);
		this.boundingBox = this.template.getBoundingBox(this.placeSettings, this.templatePosition);
	}
	static NetherMegaPiece remnant(StructureTemplateManager manager, BlockPos cell, NetherMegaRemnants.Spec spec, NetherMegaCracks cracks) {
		var piece = new NetherMegaPiece(manager, spec.template(), cell, Rotation.NONE, cracks);
		piece.placeSettings.clearProcessors();
		for (var processor : supportSettings().getProcessors()) piece.placeSettings.addProcessor(processor);
		if (cracks != null) piece.placeSettings.addProcessor(cracks);
		piece.remnant = spec; piece.installRemnant(manager); return piece;
	}
	private void installRemnant(StructureTemplateManager manager) {
		this.template = NetherMegaRemnants.template(manager.getOrCreate(remnant.template()), remnant);
		this.boundingBox = this.template.getBoundingBox(this.placeSettings, this.templatePosition);
	}
	NetherMegaPiece withFoundationAssembly(StructureTemplateManager manager, NetherMegaAssembly.Spec spec) {
		foundationAssembly = spec;
		if (spec != null) installFoundationAssembly(manager);
		return this;
	}
	private void installFoundationAssembly(StructureTemplateManager manager) {
		this.template = NetherMegaFoundationGeometry.template(this.template, manager.getOrCreate(makeTemplateLocation()), foundationAssembly, support.floorY(),
			foundationAssembly.solidRooms()==0 ? null : manager.getOrCreate(NetherMegaFoundationGeometry.SMALL));
		this.boundingBox = this.template.getBoundingBox(this.placeSettings, this.templatePosition);
	}

	static NetherMegaPiece assembled(StructureTemplateManager manager, ResourceLocation layout, BlockPos cell,
		NetherMegaAssembly.Spec spec, NetherMegaCracks cracks) {
		NetherMegaPiece piece = new NetherMegaPiece(manager, layout, cell, Rotation.NONE, cracks);
		piece.assembly = spec; piece.architecture = spec.architecture(); piece.installAssembly(manager); return piece;
	}

	NetherMegaPiece withArchitecture(NetherMegaArchitecture.Spec spec) {
		this.architecture = spec;
		if (spec != null && spec.ruined() && !architectureLayer) installLayoutRuin();
		return this;
	}
	static NetherMegaPiece architecture(StructureTemplateManager manager, ResourceLocation id, BlockPos position,
		NetherMegaArchitecture.Spec spec, NetherMegaCracks cracks) {
		NetherMegaPiece piece = new NetherMegaPiece(manager, id, position, Rotation.NONE, cracks);
		piece.architecture = spec; piece.architectureLayer = true; piece.installArchitecture(manager); return piece;
	}
	static NetherMegaPiece decor(StructureTemplateManager manager, ResourceLocation id, BlockPos position,
		Rotation rotation, NetherMegaDecor.Variant variant, NetherMegaCracks cracks) {
		NetherMegaPiece piece = new NetherMegaPiece(manager, id, position, rotation, cracks);
		piece.decor = variant; if (variant != null) piece.installDecor(); return piece;
	}

	public NetherMegaPiece(
		StructureTemplateManager templateManager,
		ResourceLocation template,
		BlockPos position,
		Rotation rotation
	) {
		this(templateManager, template, position, rotation, null, null);
	}

	NetherMegaPiece(StructureTemplateManager manager, ResourceLocation template, BlockPos cell, NetherMegaSupports.Spec support) {
		this(manager, template, cell, Rotation.NONE, support, null);
	}

	NetherMegaPiece(StructureTemplateManager manager, ResourceLocation template, BlockPos cell,
		NetherMegaSupports.Spec support, NetherMegaCracks cracks) {
		this(manager, template, cell, Rotation.NONE, support, cracks);
	}
	NetherMegaPiece(StructureTemplateManager manager, ResourceLocation template, BlockPos position,
		Rotation rotation, NetherMegaCracks cracks) {
		this(manager, template, position, rotation, null, cracks);
	}

	private NetherMegaPiece(StructureTemplateManager templateManager, ResourceLocation template, BlockPos position,
		Rotation rotation, NetherMegaSupports.Spec support, NetherMegaCracks cracks) {
		this(templateManager, template, position, rotation, support, cracks, 0);
	}

	static NetherMegaPiece narrow(StructureTemplateManager manager, ResourceLocation template, BlockPos position, int mask, NetherMegaCracks cracks) {
		return new NetherMegaPiece(manager, template, position, Rotation.NONE, null, cracks, mask);
	}

	private NetherMegaPiece(StructureTemplateManager templateManager, ResourceLocation template, BlockPos position,
		Rotation rotation, NetherMegaSupports.Spec support, NetherMegaCracks cracks, int narrowMask) {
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
		this.cracks = cracks;
		this.narrowMask = narrowMask;
		if (cracks != null) this.placeSettings.addProcessor(cracks);
		if (support != null) installSupports(templateManager, template);
		if (narrowMask != 0) installNarrow();
	}

	public NetherMegaPiece(StructureTemplateManager templateManager, CompoundTag tag) {
		super(
			Overcharged.NETHER_MEGA_PIECE_TYPE,
			tag,
			templateManager,
			ignored -> tag.contains(SUPPORT_TAG, 10) || tag.contains("MegaRemnant", 10) || tag.contains("MegaSolidFacade",10) ? supportSettings() : settings(rotationFromTag(tag))
		);
		this.rotation = rotationFromTag(tag);
		this.support = tag.contains(SUPPORT_TAG, 10) ? NetherMegaSupports.Spec.load(tag.getCompound(SUPPORT_TAG)) : null;
		this.expandedSolidOrigin = tag.getBoolean("MegaExpandedSolidOrigin");
		this.solidOriginPadding = tag.contains("MegaSolidPadding") ? tag.getInt("MegaSolidPadding") : expandedSolidOrigin ? 1 : 0;
		this.cracks = tag.contains(CRACKS_TAG, 10) ? NetherMegaCracks.load(tag.getCompound(CRACKS_TAG)) : null;
		this.narrowMask = tag.getInt("MegaNarrowMask");
		this.architecture = tag.contains("MegaArchitecture", 10) ? NetherMegaArchitecture.Spec.load(tag.getCompound("MegaArchitecture")) : null;
		this.decor = tag.contains(DECOR_TAG, 10) ? NetherMegaDecor.Variant.load(tag.getCompound(DECOR_TAG)) : null;
		this.architectureLayer = tag.getBoolean("MegaArchitectureLayer");
		this.assembly = tag.contains("MegaAssembly", 10) ? NetherMegaAssembly.Spec.load(tag.getCompound("MegaAssembly")) : null;
		if (cracks != null) this.placeSettings.addProcessor(cracks);
		if (support != null) installSupports(templateManager, makeTemplateLocation());
		this.foundationAssembly = tag.contains("MegaFoundationAssembly", 10) ? NetherMegaAssembly.Spec.load(tag.getCompound("MegaFoundationAssembly")) : null;
		if (foundationAssembly != null) installFoundationAssembly(templateManager);
		if (narrowMask != 0) installNarrow();
		if (assembly != null) installAssembly(templateManager);
		else if (architectureLayer) installArchitecture(templateManager);
		else if (architecture != null && architecture.ruined()) installLayoutRuin();
		if (decor != null) installDecor();
		this.loot = tag.contains("MegaLoot", 10) ? NetherMegaLoot.Spec.load(tag.getCompound("MegaLoot")) : null;
		this.remnant = tag.contains("MegaRemnant", 10) ? NetherMegaRemnants.Spec.load(tag.getCompound("MegaRemnant")) : null;
		if (loot != null) installLoot();
		if (remnant != null) installRemnant(templateManager);
		if (tag.contains("MegaSolidFacade",10)) {
			var facadeTag = tag.getCompound("MegaSolidFacade");
			this.solidFacade = NetherMegaSupports.Spec.load(facadeTag); this.solidFacadeSide = facadeTag.getInt("Side");
			installSolidFacade(templateManager);
		}
	}

	private void installDecor() {
		this.template = NetherMegaDecorGeometry.template(this.template, decor);
		this.boundingBox = this.template.getBoundingBox(this.placeSettings, this.templatePosition);
	}
	private void installAssembly(StructureTemplateManager manager) {
		this.template = NetherMegaAssembly.template(manager::getOrCreate, assembly);
		this.boundingBox = this.template.getBoundingBox(this.placeSettings, this.templatePosition);
	}

	private void installArchitecture(StructureTemplateManager manager) {
		this.template = NetherMegaArchitectureGeometry.template(this.template, architecture,
			architecture.variant().equals("closed_1") ? manager.getOrCreate(NetherMegaWindows.SOURCE) : this.template);
		this.template = NetherMegaRuins.template(this.template, architecture, NetherMegaRuins.Layer.ARCHITECTURE);
		this.boundingBox = this.template.getBoundingBox(this.placeSettings, this.templatePosition);
	}

	private void installLayoutRuin() {
		this.template = NetherMegaRuins.template(this.template, architecture, NetherMegaRuins.Layer.LAYOUT);
		this.boundingBox = this.template.getBoundingBox(this.placeSettings, this.templatePosition);
	}

	private void installNarrow() {
		this.template = NetherMegaNarrowLayouts.template(this.template, narrowMask);
		this.boundingBox = this.template.getBoundingBox(this.placeSettings, this.templatePosition);
	}

	private void installSupports(StructureTemplateManager manager, ResourceLocation id) {
		this.template = NetherMegaSupports.template(manager, id, support);
		if (id.equals(NetherMegaSolids.FULL) && template.getSize().getX() > 48) {
			int padding=(template.getSize().getX()-48)/2;
			this.templatePosition = this.templatePosition.offset(solidOriginPadding-padding,0,solidOriginPadding-padding);
			this.solidOriginPadding=padding; this.expandedSolidOrigin = true;
			this.placeSettings.addProcessor(new NetherMegaFacadeProtection(padding,support.floorY(),support.solidMask(),false));
		}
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
		if (expandedSolidOrigin) tag.putBoolean("MegaExpandedSolidOrigin",true);
		if (solidOriginPadding>0) tag.putInt("MegaSolidPadding",solidOriginPadding);
		if (solidFacade != null) { var facadeTag = solidFacade.save(); facadeTag.putInt("Side",solidFacadeSide); tag.put("MegaSolidFacade",facadeTag); }
		if (cracks != null) tag.put(CRACKS_TAG, cracks.save());
		if (narrowMask != 0) tag.putInt("MegaNarrowMask", narrowMask);
		if (architecture != null) tag.put("MegaArchitecture", architecture.save());
		if (architectureLayer) tag.putBoolean("MegaArchitectureLayer", true);
		if (assembly != null) tag.put("MegaAssembly", assembly.save());
		if (foundationAssembly != null) tag.put("MegaFoundationAssembly", foundationAssembly.save());
		if (decor != null) tag.put(DECOR_TAG, decor.save());
		if (loot != null) tag.put("MegaLoot", loot.save());
		if (remnant != null) tag.put("MegaRemnant", remnant.save());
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
			// StructureTemplate overwrites LootTableSeed with the placement RNG.
			// Restore the saved per-chest seed, restricted to this chunk's box.
			if (loot != null) for (var chest : loot.chests()) {
				BlockPos p = templatePosition.offset(chest.pos());
				if (boundingBox.isInside(p) && level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity container) {
					container.setLootTableSeed(chest.seed()); container.setChanged();
				}
			}
		} finally {
			EclogiteWorldgen.endStructurePlacement();
		}
	}
}
