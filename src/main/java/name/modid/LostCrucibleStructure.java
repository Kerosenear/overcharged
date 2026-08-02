package name.modid;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

public class LostCrucibleStructure extends Structure {
	public static final MapCodec<LostCrucibleStructure> CODEC = simpleCodec(LostCrucibleStructure::new);
	private static final int CRUCIBLE_CENTER_X = 3;
	private static final int CRUCIBLE_CENTER_Z = 3;

	public LostCrucibleStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int startX = context.chunkPos().getBlockX(5);
		int startZ = context.chunkPos().getBlockZ(5);
		int minimumSurface = Integer.MAX_VALUE;
		int maximumSurface = Integer.MIN_VALUE;

		for (int localX = 2; localX <= 4; localX++) {
			for (int localZ = 2; localZ <= 4; localZ++) {
				int x = startX + localX;
				int z = startZ + localZ;
				int surface = surfaceHeight(context, x, z);
				if (hasDeepWater(context, x, z, surface)) {
					return Optional.empty();
				}
				minimumSurface = Math.min(minimumSurface, surface);
				maximumSurface = Math.max(maximumSurface, surface);
			}
		}
		if (maximumSurface - minimumSurface > 1) {
			return Optional.empty();
		}

		int centerSurface = surfaceHeight(
			context,
			startX + CRUCIBLE_CENTER_X,
			startZ + CRUCIBLE_CENTER_Z
		);
		int barrelSurface = surfaceHeight(context, startX, startZ);
		if (hasDeepWater(context, startX, startZ, barrelSurface)
			|| Math.abs(barrelSurface - centerSurface) > 2) {
			return Optional.empty();
		}

		int placementY = centerSurface - context.random().nextInt(2);
		BlockPos placement = new BlockPos(startX, placementY, startZ);
		return Optional.of(new GenerationStub(
			placement,
			builder -> builder.addPiece(new LostCruciblePiece(
				context.structureTemplateManager(),
				placement,
				barrelSurface
			))
		));
	}

	@Override
	public StructureType<?> type() {
		return Overcharged.LOST_CRUCIBLE_STRUCTURE_TYPE;
	}

	private static int surfaceHeight(GenerationContext context, int x, int z) {
		return context.chunkGenerator().getBaseHeight(
			x,
			z,
			Heightmap.Types.WORLD_SURFACE_WG,
			context.heightAccessor(),
			context.randomState()
		);
	}

	private static boolean hasDeepWater(GenerationContext context, int x, int z, int surfaceHeight) {
		int oceanFloor = context.chunkGenerator().getBaseHeight(
			x,
			z,
			Heightmap.Types.OCEAN_FLOOR_WG,
			context.heightAccessor(),
			context.randomState()
		);
		return surfaceHeight - oceanFloor > 1;
	}
}
