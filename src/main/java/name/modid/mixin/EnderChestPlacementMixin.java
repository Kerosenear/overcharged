package name.modid.mixin;

import name.modid.EnderChestStorage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public class EnderChestPlacementMixin {
	@Inject(method = "place", at = @At("HEAD"), cancellable = true)
	private void preventSecondEnderChest(
		BlockPlaceContext context,
		CallbackInfoReturnable<InteractionResult> callbackInfo
	) {
		BlockItem item = (BlockItem) (Object) this;
		if (item.getBlock() == Blocks.ENDER_CHEST
			&& context.getLevel() instanceof ServerLevel level
			&& !EnderChestStorage.canPlaceChest(level)) {
			if (context.getPlayer() instanceof ServerPlayer player) {
				player.displayClientMessage(Component.translatable("message.overcharged.single_ender_chest"), true);
			}
			callbackInfo.setReturnValue(InteractionResult.FAIL);
		}
	}
}
