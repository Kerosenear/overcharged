package name.modid.mixin;

import name.modid.Overcharged;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentMenu.class)
public class EnchantmentMenuMixin {
	@Shadow @Final private ContainerLevelAccess access;

	@Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
	private void allowUnstableEnchantingTable(Player player, CallbackInfoReturnable<Boolean> callbackInfo) {
		if (access.evaluate((level, position) -> level.getBlockState(position).is(Overcharged.UNSTABLE_ENCHANTING_TABLE), false)) {
			callbackInfo.setReturnValue(true);
		}
	}
}
