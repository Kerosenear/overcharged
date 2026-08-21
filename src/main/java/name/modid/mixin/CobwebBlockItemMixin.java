package name.modid.mixin;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public class CobwebBlockItemMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void startChargingCobwebOnBlock(UseOnContext context, CallbackInfoReturnable<InteractionResult> callbackInfo) {
		if ((!context.getItemInHand().is(Items.COBWEB) && !context.getItemInHand().is(Items.TNT))
			|| !(context.getPlayer() instanceof Player player) || player.isShiftKeyDown()) {
			return;
		}
		player.startUsingItem(context.getHand());
		callbackInfo.setReturnValue(InteractionResult.CONSUME);
	}
}
