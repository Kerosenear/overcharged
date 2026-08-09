package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BedrockVolcanoPiece extends TemplateStructurePiece {
	private static final String VARIANT_TAG = "Variant";
	private static final int[] WIDTHS = {11, 11, 11, 14, 14, 16, 16};
	private static final int[] DEPTHS = {13, 13, 12, 14, 15, 18, 18};
	private static final int[] HEIGHTS = {3, 4, 5, 7, 7, 10, 9};
	private final int variant;
	private final StructureTemplate template;

	public BedrockVolcanoPiece(StructureTemplateManager templateManager, BlockPos position, int variant) {
		super(
			Overcharged.BEDROCK_VOLCANO_PIECE_TYPE,
			0,
			templateManager,
			templateForVariant(variant),
			templateForVariant(variant).toString(),
			makeSettings(),
			position
		);
		this.variant = variant;
		this.template = templateManager.getOrCreate(templateForVariant(variant));
	}

	public BedrockVolcanoPiece(StructureTemplateManager templateManager, CompoundTag tag) {
		super(Overcharged.BEDROCK_VOLCANO_PIECE_TYPE, tag, templateManager, location -> makeSettings());
		this.variant = tag.getInt(VARIANT_TAG);
		this.template = templateManager.getOrCreate(templateForVariant(variant));
	}

	public static int widthForVariant(int variant) {
		return WIDTHS[variant];
	}

	public static int depthForVariant(int variant) {
		return DEPTHS[variant];
	}

	public static int heightForVariant(int variant) {
		return HEIGHTS[variant];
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
		EclogiteWorldgen.beginStructurePlacement();
		try {
			super.postProcess(level, structureManager, chunkGenerator, random, boundingBox, chunkPosition, pivot);
		} finally {
			EclogiteWorldgen.endStructurePlacement();
		}
		if (hasLapisPortalMarkers()) {
			replaceLapisPortalMarkers(level, boundingBox);
		} else {
			placeNetherPortal(level, boundingBox);
		}
		decorateBedrock(level, boundingBox);
	}

	private void decorateBedrock(WorldGenLevel level, BoundingBox boundingBox) {
		RandomSource decorationRandom = RandomSource.create(templatePosition.asLong() ^ variant * 341873128712L);
		List<BlockPos> bedrockCandidates = new ArrayList<>();
		for (int x = templatePosition.getX(); x < templatePosition.getX() + widthForVariant(variant); x++) {
			for (int z = templatePosition.getZ(); z < templatePosition.getZ() + depthForVariant(variant); z++) {
				for (int y = templatePosition.getY(); y < templatePosition.getY() + heightForVariant(variant); y++) {
					BlockPos position = new BlockPos(x, y, z);
					if (isExposedBedrock(level, position)) {
						bedrockCandidates.add(position);
					}
				}
			}
		}
		int infusedCount = 6 + variant * 2;
		for (int index = 0; index < infusedCount && !bedrockCandidates.isEmpty(); index++) {
			BlockPos position = takeHigherWeightedCandidate(bedrockCandidates, decorationRandom);
			if (boundingBox.isInside(position)) {
				level.setBlock(position, Overcharged.INFUSED_BEDROCK.defaultBlockState(), 2);
			}
		}

		List<BlockPos> dripstoneCandidates = new ArrayList<>();
		for (int x = templatePosition.getX(); x < templatePosition.getX() + widthForVariant(variant); x++) {
			for (int z = templatePosition.getZ(); z < templatePosition.getZ() + depthForVariant(variant); z++) {
				for (int y = templatePosition.getY(); y < templatePosition.getY() + heightForVariant(variant); y++) {
					BlockPos position = new BlockPos(x, y, z);
					if (canBecomeDripstone(level, position)) {
						dripstoneCandidates.add(position);
					}
				}
			}
		}
		shuffle(dripstoneCandidates, decorationRandom);
		placeDripstoneClusters(level, dripstoneCandidates, 20 + variant * 4, decorationRandom, boundingBox);
	}

	private BlockPos takeHigherWeightedCandidate(List<BlockPos> candidates, RandomSource random) {
		double totalWeight = 0.0D;
		for (BlockPos candidate : candidates) {
			totalWeight += 1.0D + Math.max(0, candidate.getY() - templatePosition.getY()) * 2.5D;
		}

		double selectedWeight = random.nextDouble() * totalWeight;
		for (int index = 0; index < candidates.size(); index++) {
			BlockPos candidate = candidates.get(index);
			selectedWeight -= 1.0D + Math.max(0, candidate.getY() - templatePosition.getY()) * 2.5D;
			if (selectedWeight <= 0.0D) {
				return candidates.remove(index);
			}
		}
		return candidates.removeLast();
	}

	private void placeDripstoneClusters(
		WorldGenLevel level,
		List<BlockPos> candidates,
		int targetCount,
		RandomSource random,
		BoundingBox boundingBox
	) {
		Set<BlockPos> available = new HashSet<>(candidates);
		int placed = 0;
		for (BlockPos seed : candidates) {
			if (placed >= targetCount || !available.remove(seed)) {
				continue;
			}
			int clusterSize = Math.min(targetCount - placed, 3 + random.nextInt(5));
			placed += growDripstoneCluster(level, seed, clusterSize, available, random, boundingBox);
		}
	}

	private static int growDripstoneCluster(
		WorldGenLevel level,
		BlockPos seed,
		int clusterSize,
		Set<BlockPos> available,
		RandomSource random,
		BoundingBox boundingBox
	) {
		ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
		frontier.add(seed);
		int placed = 0;
		while (!frontier.isEmpty() && placed < clusterSize) {
			BlockPos position = frontier.removeFirst();
			if (!canBecomeDripstone(level, position)) {
				continue;
			}
			boolean placeStalagmite = random.nextFloat() < 0.35F;
			if (boundingBox.isInside(position)) {
				level.setBlock(position, Blocks.DRIPSTONE_BLOCK.defaultBlockState(), 2);
				if (placeStalagmite) {
					placeStalagmite(level, position, boundingBox);
				}
			}
			placed++;
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos neighbor = position.relative(direction);
				if (available.remove(neighbor)) {
					frontier.addLast(neighbor);
				}
			}
		}
		return placed;
	}

	private void placeNetherPortal(WorldGenLevel level, BoundingBox boundingBox) {
		Vent vent = findVent();
		if (vent != null) {
			clearVent(level, vent, boundingBox);
			for (BlockPos localPosition : vent.cavity()) {
				BlockPos portalPosition = templatePosition.offset(localPosition);
				if (boundingBox.isInside(portalPosition)) {
					level.setBlock(portalPosition, Overcharged.VOLCANO_NETHER_PORTAL.defaultBlockState(), 2);
					HomePortalLinks.registerVolcanoPortal(level.getLevel(), portalPosition);
				}
			}
			return;
		}

		BlockPos portalPosition = findFallbackPortalPosition(level);
		if (portalPosition != null && boundingBox.isInside(portalPosition)) {
			level.setBlock(portalPosition, Overcharged.VOLCANO_NETHER_PORTAL.defaultBlockState(), 2);
			HomePortalLinks.registerVolcanoPortal(level.getLevel(), portalPosition);
		}
	}

	private boolean hasLapisPortalMarkers() {
		CompoundTag savedTemplate = template.save(new CompoundTag());
		ListTag palette = savedTemplate.getList(StructureTemplate.PALETTE_TAG, Tag.TAG_COMPOUND);
		ListTag blocks = savedTemplate.getList(StructureTemplate.BLOCKS_TAG, Tag.TAG_COMPOUND);
		for (int index = 0; index < blocks.size(); index++) {
			CompoundTag blockTag = blocks.getCompound(index);
			int stateIndex = blockTag.getInt(StructureTemplate.BLOCK_TAG_STATE);
			if (stateIndex >= 0 && stateIndex < palette.size()
				&& palette.getCompound(stateIndex).getString("Name").equals("minecraft:lapis_block")) {
				return true;
			}
		}
		return false;
	}

	private void replaceLapisPortalMarkers(WorldGenLevel level, BoundingBox boundingBox) {
		CompoundTag savedTemplate = template.save(new CompoundTag());
		ListTag palette = savedTemplate.getList(StructureTemplate.PALETTE_TAG, Tag.TAG_COMPOUND);
		ListTag blocks = savedTemplate.getList(StructureTemplate.BLOCKS_TAG, Tag.TAG_COMPOUND);
		for (int index = 0; index < blocks.size(); index++) {
			CompoundTag blockTag = blocks.getCompound(index);
			int stateIndex = blockTag.getInt(StructureTemplate.BLOCK_TAG_STATE);
			if (stateIndex < 0 || stateIndex >= palette.size()
				|| !palette.getCompound(stateIndex).getString("Name").equals("minecraft:lapis_block")) {
				continue;
			}

			ListTag localPosition = blockTag.getList(StructureTemplate.BLOCK_TAG_POS, Tag.TAG_INT);
			BlockPos portalPosition = templatePosition.offset(localPosition.getInt(0), localPosition.getInt(1), localPosition.getInt(2));
			if (!boundingBox.isInside(portalPosition)) {
				continue;
			}

			level.setBlock(portalPosition, Overcharged.VOLCANO_NETHER_PORTAL.defaultBlockState(), 2);
			HomePortalLinks.registerVolcanoPortal(level.getLevel(), portalPosition);
			for (int offsetY = 1; offsetY <= 3; offsetY++) {
				BlockPos accessPosition = portalPosition.above(offsetY);
				if (boundingBox.isInside(accessPosition)) {
					level.setBlock(accessPosition, Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
	}

	private Vent findVent() {
		CompoundTag savedTemplate = template.save(new CompoundTag());
		ListTag palette = savedTemplate.getList(StructureTemplate.PALETTE_TAG, Tag.TAG_COMPOUND);
		Set<Integer> airStates = new HashSet<>();
		for (int index = 0; index < palette.size(); index++) {
			String blockName = palette.getCompound(index).getString("Name");
			if (blockName.equals("minecraft:air") || blockName.equals("minecraft:structure_void")) {
				airStates.add(index);
			}
		}

		Set<BlockPos> templateBlocks = new HashSet<>();
		ListTag blocks = savedTemplate.getList(StructureTemplate.BLOCKS_TAG, Tag.TAG_COMPOUND);
		for (int index = 0; index < blocks.size(); index++) {
			CompoundTag blockTag = blocks.getCompound(index);
			if (airStates.contains(blockTag.getInt(StructureTemplate.BLOCK_TAG_STATE))) {
				continue;
			}
			ListTag position = blockTag.getList(StructureTemplate.BLOCK_TAG_POS, Tag.TAG_INT);
			templateBlocks.add(new BlockPos(position.getInt(0), position.getInt(1), position.getInt(2)));
		}

		Vent bestVent = null;
		int bestScore = Integer.MAX_VALUE;
		for (int y = 1; y < heightForVariant(variant); y++) {
			Set<BlockPos> visited = new HashSet<>();
			for (int x = 1; x < widthForVariant(variant) - 1; x++) {
				for (int z = 1; z < depthForVariant(variant) - 1; z++) {
					BlockPos start = new BlockPos(x, y, z);
					if (templateBlocks.contains(start) || !visited.add(start)) {
						continue;
					}

					Cavity cavity = collectCavity(start, templateBlocks, visited);
					BlockPos portalPosition = findCavityFloor(cavity.positions(), templateBlocks);
					if (cavity.touchesBoundary() || portalPosition == null || cavity.positions().size() > 32) {
						continue;
					}

					int score = Math.abs(cavity.positions().size() - 10) * 20 + y * 2;
					if (score < bestScore) {
						bestScore = score;
						bestVent = new Vent(cavity.positions(), portalPosition, templateBlocks);
					}
				}
			}
		}
		return bestVent;
	}

	private Cavity collectCavity(BlockPos start, Set<BlockPos> templateBlocks, Set<BlockPos> visited) {
		ArrayDeque<BlockPos> pending = new ArrayDeque<>();
		List<BlockPos> cavity = new ArrayList<>();
		boolean touchesBoundary = false;
		pending.add(start);
		while (!pending.isEmpty()) {
			BlockPos current = pending.removeFirst();
			cavity.add(current);
			for (Direction direction : Direction.Plane.HORIZONTAL) {
				BlockPos neighbor = current.relative(direction);
				if (neighbor.getX() <= 0 || neighbor.getX() >= widthForVariant(variant) - 1
					|| neighbor.getZ() <= 0 || neighbor.getZ() >= depthForVariant(variant) - 1) {
					touchesBoundary = true;
					continue;
				}
				if (templateBlocks.contains(neighbor) || !visited.add(neighbor)) {
					continue;
				}
				pending.addLast(neighbor);
			}
		}
		return new Cavity(cavity, touchesBoundary);
	}

	private static BlockPos findCavityFloor(List<BlockPos> cavity, Set<BlockPos> templateBlocks) {
		BlockPos bestPosition = null;
		double centerX = cavity.stream().mapToInt(BlockPos::getX).average().orElse(0.0D);
		double centerZ = cavity.stream().mapToInt(BlockPos::getZ).average().orElse(0.0D);
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos position : cavity) {
			double distance = Math.pow(position.getX() - centerX, 2) + Math.pow(position.getZ() - centerZ, 2);
			if (templateBlocks.contains(position.below()) && distance < bestDistance) {
				bestPosition = position;
				bestDistance = distance;
			}
		}
		return bestPosition;
	}

	private void clearVent(WorldGenLevel level, Vent vent, BoundingBox boundingBox) {
		for (BlockPos localPosition : vent.cavity()) {
			clearTemplateAir(level, localPosition, vent.templateBlocks(), boundingBox);
			for (int y = localPosition.getY() + 1; y < heightForVariant(variant) + 3; y++) {
				clearTemplateAir(level, new BlockPos(localPosition.getX(), y, localPosition.getZ()), vent.templateBlocks(), boundingBox);
			}
		}
	}

	private void clearTemplateAir(WorldGenLevel level, BlockPos localPosition, Set<BlockPos> templateBlocks, BoundingBox boundingBox) {
		BlockPos worldPosition = templatePosition.offset(localPosition);
		if (!templateBlocks.contains(localPosition) && boundingBox.isInside(worldPosition)) {
			level.setBlock(worldPosition, Blocks.AIR.defaultBlockState(), 2);
		}
	}

	private BlockPos findFallbackPortalPosition(WorldGenLevel level) {
		int centerX = templatePosition.getX() + widthForVariant(variant) / 2;
		int centerZ = templatePosition.getZ() + depthForVariant(variant) / 2;
		BlockPos bestPosition = null;
		int bestScore = Integer.MAX_VALUE;
		for (int y = templatePosition.getY(); y < templatePosition.getY() + heightForVariant(variant); y++) {
			for (int x = centerX - 3; x <= centerX + 3; x++) {
				for (int z = centerZ - 3; z <= centerZ + 3; z++) {
					BlockPos position = new BlockPos(x, y, z);
					if (!isPortalFloor(level, position)) {
						continue;
					}
					int score = (y - templatePosition.getY()) * 100 + Math.abs(x - centerX) + Math.abs(z - centerZ);
					if (score < bestScore) {
						bestScore = score;
						bestPosition = position;
					}
				}
			}
		}
		return bestPosition;
	}

	private static boolean isPortalFloor(WorldGenLevel level, BlockPos position) {
		return level.getBlockState(position).canOcclude()
			&& level.isEmptyBlock(position.above());
	}

	private record Vent(List<BlockPos> cavity, BlockPos portalPosition, Set<BlockPos> templateBlocks) {
	}

	private record Cavity(List<BlockPos> positions, boolean touchesBoundary) {
	}

	private static boolean canBecomeDripstone(WorldGenLevel level, BlockPos position) {
		BlockState state = level.getBlockState(position);
		return state.canOcclude()
			&& !state.is(Overcharged.INFUSED_BEDROCK)
			&& level.isEmptyBlock(position.above());
	}

	private static void placeStalagmite(WorldGenLevel level, BlockPos base, BoundingBox boundingBox) {
		BlockPos position = base.above();
		if (boundingBox.isInside(position) && level.isEmptyBlock(position)) {
			level.setBlock(position, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP), 2);
		}
	}

	private static boolean isExposedBedrock(WorldGenLevel level, BlockPos position) {
		if (!level.getBlockState(position).is(Blocks.BEDROCK)) {
			return false;
		}
		for (Direction direction : Direction.values()) {
			if (level.getBlockState(position.relative(direction)).is(Overcharged.VOLCANO_NETHER_PORTAL)) {
				return false;
			}
			if (level.isEmptyBlock(position.relative(direction))) {
				return true;
			}
		}
		return false;
	}

	private static void shuffle(List<BlockPos> positions, RandomSource random) {
		for (int index = positions.size() - 1; index > 0; index--) {
			int otherIndex = random.nextInt(index + 1);
			BlockPos position = positions.get(index);
			positions.set(index, positions.get(otherIndex));
			positions.set(otherIndex, position);
		}
	}

	private static ResourceLocation templateForVariant(int variant) {
		return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "bedrock_volcano_" + (variant + 1));
	}

	private static StructurePlaceSettings makeSettings() {
		return new StructurePlaceSettings().addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
	}
}
