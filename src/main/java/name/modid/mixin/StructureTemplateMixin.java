package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Mixin(StructureTemplate.class)
public class StructureTemplateMixin {
	@Inject(method = "createEntityIgnoreException", at = @At("HEAD"), cancellable = true)
	private static void removeTemplateArmorStands(
		ServerLevelAccessor level,
		CompoundTag entityTag,
		CallbackInfoReturnable<Optional<Entity>> callbackInfo
	) {
		if ("minecraft:armor_stand".equals(entityTag.getString("id"))) {
			callbackInfo.setReturnValue(Optional.empty());
		}
	}

	@Inject(method = "processBlockInfos", at = @At("RETURN"), cancellable = true)
	private static void replaceOverworldBrewingStands(
		ServerLevelAccessor level,
		BlockPos offset,
		BlockPos pivot,
		StructurePlaceSettings settings,
		List<StructureTemplate.StructureBlockInfo> blockInfos,
		CallbackInfoReturnable<List<StructureTemplate.StructureBlockInfo>> callbackInfo
	) {
		List<StructureTemplate.StructureBlockInfo> processed = callbackInfo.getReturnValue();
		List<StructureTemplate.StructureBlockInfo> replaced = null;
		for (int index = 0; index < processed.size(); index++) {
			StructureTemplate.StructureBlockInfo info = processed.get(index);
			boolean replaceBrewingStand = level.getLevel().dimension() == Level.OVERWORLD
				&& info.state().is(Blocks.BREWING_STAND);
			boolean replaceFurnaceVariant = info.state().is(Blocks.SMOKER)
				|| info.state().is(Blocks.BLAST_FURNACE);
			boolean removeGrindstone = info.state().is(Blocks.GRINDSTONE);
			if (!replaceBrewingStand && !replaceFurnaceVariant && !removeGrindstone) {
				continue;
			}
			if (replaced == null) {
				replaced = new ArrayList<>(processed);
			}
			if (replaceFurnaceVariant) {
				BlockState furnaceState = Blocks.FURNACE.defaultBlockState()
					.setValue(
						AbstractFurnaceBlock.FACING,
						info.state().getValue(AbstractFurnaceBlock.FACING)
					);
				replaced.set(index, new StructureTemplate.StructureBlockInfo(
					info.pos(),
					furnaceState,
					null
				));
				continue;
			}
			if (removeGrindstone) {
				replaced.set(index, new StructureTemplate.StructureBlockInfo(
					info.pos(),
					Blocks.AIR.defaultBlockState(),
					null
				));
				continue;
			}
			replaced.set(index, new StructureTemplate.StructureBlockInfo(
				info.pos(),
				Overcharged.BASIC_BREWING_STAND.defaultBlockState(),
				info.nbt()
			));
		}
		if (replaced != null) {
			processed = replaced;
		}

		if (processed != callbackInfo.getReturnValue()) {
			callbackInfo.setReturnValue(processed);
		}
	}
}
