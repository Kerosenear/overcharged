package name.modid.mixin;

import name.modid.QuiverManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class LivingEntityProjectileMixin {
	@Inject(method = "getProjectile", at = @At("HEAD"), cancellable = true)
	private void selectQuiverProjectile(ItemStack weapon, CallbackInfoReturnable<ItemStack> callbackInfo) {
		if (!(weapon.getItem() instanceof ProjectileWeaponItem)) {
			return;
		}
		Player player = (Player) (Object) this;
		ItemStack projectile = QuiverManager.findProjectile(player, weapon);
		if (!projectile.isEmpty()) {
			callbackInfo.setReturnValue(projectile);
		}
	}
}
