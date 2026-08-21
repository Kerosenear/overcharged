package name.modid;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Optional;

/** Places one of the player-made surface stone templates on a sufficiently level dry patch. */
public class SurfaceStoneDepositStructure extends Structure {
	public static final MapCodec<SurfaceStoneDepositStructure> CODEC = simpleCodec(SurfaceStoneDepositStructure::new);

	public SurfaceStoneDepositStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int variant = context.random().nextInt(5);
		StructureTemplate template = context.structureTemplateManager().getOrCreate(templateForVariant(variant));
		Vec3i size = template.getSize();
		int centerX = context.chunkPos().getMinBlockX() + 8;
		int centerZ = context.chunkPos().getMinBlockZ() + 8;
		int placementX = centerX - size.getX() / 2;
		int placementZ = centerZ - size.getZ() / 2;
		int minimumSurface = Integer.MAX_VALUE;
		int maximumSurface = Integer.MIN_VALUE;

		for (int x = placementX; x < placementX + size.getX(); x++) {
			for (int z = placementZ; z < placementZ + size.getZ(); z++) {
				int surface = surfaceHeight(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
				int oceanFloor = surfaceHeight(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG);
				if (surface - oceanFloor > 1) {
					return Optional.empty();
				}
				minimumSurface = Math.min(minimumSurface, surface);
				maximumSurface = Math.max(maximumSurface, surface);
			}
		}

		// Surface structures are placed before vegetation. A six-block tolerance keeps
		// deposits common in forests and snowy terrain without putting them on cliffs.
		if (maximumSurface - minimumSurface > 6) {
			return Optional.empty();
		}

		// OCEAN_FLOOR ignores thin snow and plants, so the bottom template layer is
		// embedded in actual ground rather than floating on seasonal surface cover.
		int placementY = surfaceHeight(context, centerX, centerZ, Heightmap.Types.OCEAN_FLOOR_WG) - 1;
		BlockPos placement = new BlockPos(placementX, placementY, placementZ);
		return Optional.of(new GenerationStub(
			placement,
			builder -> builder.addPiece(new SurfaceStoneDepositPiece(
				context.structureTemplateManager(), placement, variant
			))
		));
	}

	@Override
	public StructureType<?> type() {
		return Overcharged.SURFACE_STONE_DEPOSIT_STRUCTURE_TYPE;
	}

	private static int surfaceHeight(GenerationContext context, int x, int z, Heightmap.Types heightmap) {
		return context.chunkGenerator().getBaseHeight(x, z, heightmap, context.heightAccessor(), context.randomState());
	}

	private static ResourceLocation templateForVariant(int variant) {
		return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "stone_" + (variant + 1));
	}
}
