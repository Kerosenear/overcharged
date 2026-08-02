package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

public final class DungeonMonumentGenerator {
	private static final float MONUMENT_CHANCE = 0.10F;
	private static final ResourceLocation MONUMENT_TEMPLATE =
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "dungeon_monument");

	private DungeonMonumentGenerator() {
	}

	public static void placeAboveDungeon(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		if (context.random().nextFloat() >= MONUMENT_CHANCE) {
			return;
		}

		WorldGenLevel level = context.level();
		StructureTemplate template = level.getLevel()
			.getStructureManager()
			.get(MONUMENT_TEMPLATE)
			.orElse(null);
		if (template == null) {
			Overcharged.LOGGER.warn("Missing dungeon monument template: {}", MONUMENT_TEMPLATE);
			return;
		}

		BlockPos dungeonPosition = context.origin();
		Vec3i size = template.getSize();
		int startX = dungeonPosition.getX() - size.getX() / 2;
		int startZ = dungeonPosition.getZ() - size.getZ() / 2;
		int surfaceY = level.getHeight(
			Heightmap.Types.OCEAN_FLOOR_WG,
			dungeonPosition.getX(),
			dungeonPosition.getZ()
		);
		int burialDepth = 1 + context.random().nextInt(2);
		BlockPos placementPosition = new BlockPos(startX, surfaceY - burialDepth, startZ);
		StructurePlaceSettings settings = new StructurePlaceSettings()
			.setIgnoreEntities(false)
			.addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);

		template.placeInWorld(
			level,
			placementPosition,
			placementPosition,
			settings,
			context.random(),
			2
		);
	}
}
