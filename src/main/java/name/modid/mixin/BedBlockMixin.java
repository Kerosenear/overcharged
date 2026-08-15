package name.modid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BedBlock.class)
public class BedBlockMixin {
	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void disableSleeping(
		BlockState state,
		Level level,
		BlockPos position,
		Player player,
		BlockHitResult hitResult,
		CallbackInfoReturnable<InteractionResult> callbackInfo
	) {
		if (!BedBlock.canSetSpawn(level)) {
			return;
		}
		if (!level.isClientSide) {
			player.displayClientMessage(Component.translatable("message.overcharged.sleep_disabled"), true);
		}
		callbackInfo.setReturnValue(InteractionResult.sidedSuccess(level.isClientSide));
	}
}
