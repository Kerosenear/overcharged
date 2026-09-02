package name.modid.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import name.modid.Overcharged;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FishingHookRenderer.class)
public class FishingHookRendererMixin {
	@ModifyExpressionValue(
		method = "getPlayerHandPos",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"
		)
	)
	private boolean recognizeBlazeRodInMainHand(boolean vanillaFishingRod, Player player) {
		return vanillaFishingRod || player.getMainHandItem().is(Overcharged.BLAZE_FISHING_ROD);
	}
}
