package name.modid.mixin;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Block.class)
public class ObsidianExplosionMixin {
	@Inject(method = "getExplosionResistance", at = @At("HEAD"), cancellable = true)
	private void giveObsidianBedrockResistance(CallbackInfoReturnable<Float> callbackInfo) {
		Block block = (Block) (Object) this;
		if (block == Blocks.OBSIDIAN
			|| block == Blocks.CRYING_OBSIDIAN
			|| block == Blocks.DRIPSTONE_BLOCK
			|| block == Blocks.POINTED_DRIPSTONE) {
			callbackInfo.setReturnValue(Blocks.BEDROCK.getExplosionResistance());
		}
	}
}
