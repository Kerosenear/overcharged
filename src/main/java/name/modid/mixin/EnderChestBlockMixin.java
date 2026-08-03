package name.modid.mixin;

import name.modid.EnderChestStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnderChestBlock.class)
public class EnderChestBlockMixin {
	@Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
	private void openWorldEnderChest(
		BlockState state,
		Level level,
		BlockPos position,
		Player player,
		BlockHitResult hitResult,
		CallbackInfoReturnable<InteractionResult> callbackInfo
	) {
		if (level instanceof ServerLevel serverLevel
			&& player instanceof ServerPlayer serverPlayer
			&& serverLevel.getBlockEntity(position) instanceof EnderChestBlockEntity chest) {
			EnderChestStorage.open(serverPlayer, serverLevel, position, chest);
		}
		callbackInfo.setReturnValue(InteractionResult.SUCCESS);
	}
}
