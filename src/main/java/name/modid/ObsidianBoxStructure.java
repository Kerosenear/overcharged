package name.modid;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

public class ObsidianBoxStructure extends Structure {
	public static final MapCodec<ObsidianBoxStructure> CODEC = simpleCodec(ObsidianBoxStructure::new);
	private static final int MIN_PLACEMENT_Y = -20;
	private static final int MAX_PLACEMENT_Y = 40;

	public ObsidianBoxStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int x = context.chunkPos().getBlockX(4);
		int z = context.chunkPos().getBlockZ(4);
		int y = MIN_PLACEMENT_Y + context.random().nextInt(MAX_PLACEMENT_Y - MIN_PLACEMENT_Y + 1);
		BlockPos placement = new BlockPos(x, y, z);
		return Optional.of(new GenerationStub(
			placement,
			builder -> builder.addPiece(new ObsidianBoxPiece(context.structureTemplateManager(), placement))
		));
	}

	@Override
	public StructureType<?> type() {
		return Overcharged.OBSIDIAN_BOX_STRUCTURE_TYPE;
	}
}
