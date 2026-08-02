package name.modid.mixin;

import com.mojang.datafixers.util.Either;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SinglePoolElement.class)
public class SinglePoolElementMixin {
	@Shadow
	@Final
	protected Either<ResourceLocation, StructureTemplate> template;

	@Inject(method = "place", at = @At("RETURN"))
	private void addVillageCampfire(
		StructureTemplateManager templateManager,
		WorldGenLevel level,
		StructureManager structureManager,
		ChunkGenerator chunkGenerator,
		BlockPos position,
		BlockPos pivot,
		Rotation rotation,
		BoundingBox chunkBounds,
		RandomSource placementRandom,
		LiquidSettings liquidSettings,
		boolean keepJigsaws,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		ResourceLocation templateId = template.left().orElse(null);
		if (!callbackInfo.getReturnValue()
			|| templateId == null
			|| !isVillageTownCenter(templateId)) {
			return;
		}

		RandomSource random = RandomSource.create(level.getLevel().getSeed() ^ position.asLong());
		if (random.nextInt(5) != 0) {
			return;
		}

		BoundingBox templateBounds = ((SinglePoolElement) (Object) this)
			.getBoundingBox(templateManager, position, rotation);
		BlockPos target = chooseCampfirePosition(level, templateBounds, random);
		if (target == null || !chunkBounds.isInside(target)) {
			return;
		}

		level.setBlock(
			target,
			Blocks.CAMPFIRE.defaultBlockState().setValue(
				CampfireBlock.FACING,
				net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(random)
			),
			3
		);
	}

	@Inject(method = "place", at = @At("RETURN"))
	private void reduceVillageFarmCrops(
		StructureTemplateManager templateManager,
		WorldGenLevel level,
		StructureManager structureManager,
		ChunkGenerator chunkGenerator,
		BlockPos position,
		BlockPos pivot,
		Rotation rotation,
		BoundingBox chunkBounds,
		RandomSource placementRandom,
		LiquidSettings liquidSettings,
		boolean keepJigsaws,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		ResourceLocation templateId = template.left().orElse(null);
		if (!callbackInfo.getReturnValue() || templateId == null || !isVillageFarm(templateId)) {
			return;
		}

		BoundingBox templateBounds = ((SinglePoolElement) (Object) this)
			.getBoundingBox(templateManager, position, rotation);
		int minX = Math.max(templateBounds.minX(), chunkBounds.minX());
		int minY = Math.max(templateBounds.minY(), chunkBounds.minY());
		int minZ = Math.max(templateBounds.minZ(), chunkBounds.minZ());
		int maxX = Math.min(templateBounds.maxX(), chunkBounds.maxX());
		int maxY = Math.min(templateBounds.maxY(), chunkBounds.maxY());
		int maxZ = Math.min(templateBounds.maxZ(), chunkBounds.maxZ());
		RandomSource random = RandomSource.create(level.getLevel().getSeed() ^ position.asLong());
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int y = minY; y <= maxY; y++) {
			for (int z = minZ; z <= maxZ; z++) {
				for (int x = minX; x <= maxX; x++) {
					cursor.set(x, y, z);
					if (level.getBlockState(cursor).getBlock() instanceof CropBlock && random.nextInt(5) != 0) {
						level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 2);
					}
				}
			}
		}
	}

	private static boolean isVillageTownCenter(ResourceLocation templateId) {
		String path = templateId.getPath();
		return templateId.getNamespace().equals("minecraft")
			&& path.startsWith("village/")
			&& path.contains("/town_centers/");
	}

	private static boolean isVillageFarm(ResourceLocation templateId) {
		String path = templateId.getPath();
		return templateId.getNamespace().equals("minecraft")
			&& path.startsWith("village/")
			&& path.contains("/houses/")
			&& path.contains("farm");
	}

	private static BlockPos chooseCampfirePosition(
		WorldGenLevel level,
		BoundingBox bounds,
		RandomSource random
	) {
		for (int attempt = 0; attempt < 8; attempt++) {
			boolean alongX = random.nextBoolean();
			boolean positiveSide = random.nextBoolean();
			int x = alongX
				? random.nextInt(bounds.minX(), bounds.maxX() + 1)
				: (positiveSide ? bounds.maxX() + 2 : bounds.minX() - 2);
			int z = alongX
				? (positiveSide ? bounds.maxZ() + 2 : bounds.minZ() - 2)
				: random.nextInt(bounds.minZ(), bounds.maxZ() + 1);
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos target = new BlockPos(x, y, z);
			if (level.isEmptyBlock(target)
				&& level.getBlockState(target.below()).isSolid()
				&& level.getFluidState(target).isEmpty()) {
				return target;
			}
		}
		return null;
	}
}
