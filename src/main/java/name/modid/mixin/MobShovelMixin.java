package name.modid.mixin;

import name.modid.DisabledTools;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public class MobShovelMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void removeEquippedDisabledTools(CallbackInfo callbackInfo) {
		Mob mob = (Mob) (Object) this;
		if (mob.level().isClientSide) {
			return;
		}
		if (mob instanceof Phantom) {
			mob.discard();
			callbackInfo.cancel();
			return;
		}
		for (InteractionHand hand : InteractionHand.values()) {
			if (DisabledTools.isShovel(mob.getItemInHand(hand))
				|| DisabledTools.isNonIronHoe(mob.getItemInHand(hand))) {
				mob.setItemInHand(hand, ItemStack.EMPTY);
			}
		}
	}
}
