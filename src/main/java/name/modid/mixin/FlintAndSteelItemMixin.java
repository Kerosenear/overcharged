package name.modid.mixin;

import name.modid.FlintFireTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FlintAndSteelItem.class)
public class FlintAndSteelItemMixin {
	@Inject(method = "useOn", at = @At("RETURN"))
	private void protectPlacedFire(
		UseOnContext context,
		CallbackInfoReturnable<InteractionResult> callbackInfo
	) {
		if (!(context.getLevel() instanceof ServerLevel level)
			|| !callbackInfo.getReturnValue().consumesAction()) {
			return;
		}

		BlockPos firePos = context.getClickedPos().relative(context.getClickedFace());
		if (level.getBlockState(firePos).is(Blocks.FIRE)) {
			FlintFireTracker.protect(level, firePos);
		}
	}
}
