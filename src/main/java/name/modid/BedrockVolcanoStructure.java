package name.modid;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

public class BedrockVolcanoStructure extends Structure {
	public static final MapCodec<BedrockVolcanoStructure> CODEC = simpleCodec(BedrockVolcanoStructure::new);

	public BedrockVolcanoStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int chunkX = context.chunkPos().getMinBlockX();
		int chunkZ = context.chunkPos().getMinBlockZ();
		int variant = context.random().nextInt(7);
		BlockPos bestCenter = null;
		int bestScore = -1;
		for (int localX = 3; localX <= 13; localX += 2) {
			for (int localZ = 3; localZ <= 13; localZ += 2) {
				int x = chunkX + localX;
				int z = chunkZ + localZ;
				int score = openBedrockPatchScore(x, z);
				if (score > bestScore) {
					bestScore = score;
					bestCenter = new BlockPos(x, -61, z);
				}
			}
		}
		if (bestCenter == null || bestScore < 26) {
			return Optional.empty();
		}

		int width = BedrockVolcanoPiece.widthForVariant(variant);
		int depth = BedrockVolcanoPiece.depthForVariant(variant);
		int baseY = -62 + context.random().nextInt(3);
		BlockPos placement = new BlockPos(
			bestCenter.getX() - width / 2,
			baseY,
			bestCenter.getZ() - depth / 2
		);
		return Optional.of(new GenerationStub(
			placement,
			builder -> builder.addPiece(new BedrockVolcanoPiece(
				context.structureTemplateManager(),
				placement,
				variant
			))
		));
	}

	@Override
	public StructureType<?> type() {
		return Overcharged.BEDROCK_VOLCANO_STRUCTURE_TYPE;
	}

	private static int openBedrockPatchScore(int centerX, int centerZ) {
		int score = 0;
		for (int offsetX = -5; offsetX <= 5; offsetX++) {
			for (int offsetZ = -5; offsetZ <= 5; offsetZ++) {
				if (EclogiteWorldgen.isLowerCavernOpen(new BlockPos(centerX + offsetX, -60, centerZ + offsetZ))) {
					score++;
				}
			}
		}
		return score;
	}
}
