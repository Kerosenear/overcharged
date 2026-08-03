package name.modid.mixin;

import name.modid.EclogiteWorldgen;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(OreFeature.class)
public class OreFeatureMixin {
	@Redirect(
		method = "canPlaceOre",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/RuleTest;test(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;)Z"
		)
	)
	private static boolean treatEclogiteAsDeepslateForOreGeneration(RuleTest ruleTest, BlockState state, RandomSource random) {
		return ruleTest.test(EclogiteWorldgen.stateForOreReplacementTest(state), random);
	}

	@Redirect(
		method = "doPlace",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;"
		)
	)
	private BlockState replaceDeepslateOre(
		LevelChunkSection section,
		int localX,
		int localY,
		int localZ,
		BlockState state,
		boolean lock
	) {
		BlockState existingState = section.getBlockState(localX, localY, localZ);
		if (state.is(net.minecraft.world.level.block.Blocks.GRAVEL)
			&& (existingState.is(name.modid.Overcharged.ECLOGITE)
				|| existingState.is(net.minecraft.world.level.block.Blocks.DEEPSLATE)
				|| existingState.is(name.modid.Overcharged.TOUGH_BASALT)
				|| existingState.is(net.minecraft.world.level.block.Blocks.BASALT)
				|| existingState.is(net.minecraft.world.level.block.Blocks.BLACKSTONE))) {
			return existingState;
		}
		BlockState replacementState = existingState.is(name.modid.Overcharged.ECLOGITE)
			? EclogiteWorldgen.replaceDeepslateOre(state)
			: state;
		return section.setBlockState(localX, localY, localZ, replacementState, lock);
	}
}
