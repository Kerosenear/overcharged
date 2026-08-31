package name.modid.mixin;

import name.modid.NetherMegaStructure;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkGenerator.class)
public abstract class ChunkGeneratorMixin {
	@Inject(method = "createStructures", at = @At("TAIL"))
	private void overcharged$createNetherMegaStructure(
		RegistryAccess registryAccess,
		ChunkGeneratorStructureState structureState,
		StructureManager structureManager,
		ChunkAccess chunk,
		StructureTemplateManager templateManager,
		CallbackInfo callbackInfo
	) {
		ChunkGenerator generator = (ChunkGenerator) (Object) this;
		if (generator.getSeaLevel() != 25) return;

		ChunkPos chunkPos = chunk.getPos();
		if (Math.floorMod(chunkPos.x, NetherMegaStructure.SECTOR_CHUNKS) != 0
			|| Math.floorMod(chunkPos.z, NetherMegaStructure.SECTOR_CHUNKS) != 0) return;

		Structure mega = registryAccess.registryOrThrow(Registries.STRUCTURE)
			.getOptional(NetherMegaStructure.KEY.location())
			.orElse(null);
		if (!(mega instanceof NetherMegaStructure netherMega) || chunk.getStartForStructure(mega) != null) return;

		PiecesContainer pieces = netherMega.createConfiguredPieces(templateManager, chunkPos, structureState.getLevelSeed());
		if (!pieces.isEmpty()) {
			chunk.setStartForStructure(mega, new StructureStart(mega, chunkPos, 0, pieces));
		}
	}
}
