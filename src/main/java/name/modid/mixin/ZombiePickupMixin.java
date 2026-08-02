package name.modid.mixin;

import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Zombie.class)
public class ZombiePickupMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void alwaysAllowItemPickup(CallbackInfo callbackInfo) {
		Zombie zombie = (Zombie) (Object) this;
		if (!zombie.level().isClientSide() && !zombie.canPickUpLoot()) {
			zombie.setCanPickUpLoot(true);
		}
	}
}
