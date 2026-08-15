package name.modid.mixin;

import name.modid.QuiverManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ProjectileWeaponItem.class)
public class ProjectileWeaponItemMixin {
	private static final ThreadLocal<Integer> OVERCHARGED_INITIAL_PROJECTILE_COUNT = new ThreadLocal<>();

	@Inject(method = "draw", at = @At("HEAD"))
	private static void rememberProjectileCount(ItemStack weapon, ItemStack projectile, LivingEntity shooter, CallbackInfoReturnable<List<ItemStack>> callbackInfo) {
		OVERCHARGED_INITIAL_PROJECTILE_COUNT.set(projectile.getCount());
	}

	@Inject(method = "draw", at = @At("RETURN"))
	private static void consumeQuiverAmmo(ItemStack weapon, ItemStack projectile, LivingEntity shooter, CallbackInfoReturnable<List<ItemStack>> callbackInfo) {
		int initialCount = OVERCHARGED_INITIAL_PROJECTILE_COUNT.get() == null ? projectile.getCount() : OVERCHARGED_INITIAL_PROJECTILE_COUNT.get();
		OVERCHARGED_INITIAL_PROJECTILE_COUNT.remove();
		QuiverManager.consumePendingAmmo(projectile, initialCount - projectile.getCount());
	}
}
