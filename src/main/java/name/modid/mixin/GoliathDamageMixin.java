package name.modid.mixin;

import name.modid.NamedItemEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
public abstract class GoliathDamageMixin {
	private static final float ONE_HEART_DAMAGE = 2.0F;

	@Redirect(
		method = "actuallyHurt",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"
		)
	)
	private void negateGoliathChipDamage(LivingEntity entity, float newHealth) {
		if ((Object) this instanceof Player player
			&& NamedItemEffects.isGoliath(player.getItemBySlot(EquipmentSlot.CHEST))
			&& entity.getHealth() - newHealth < ONE_HEART_DAMAGE) {
			return;
		}
		entity.setHealth(newHealth);
	}
}
