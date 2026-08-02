package name.modid.mixin;

import name.modid.ModBalanceConfig;
import net.minecraft.world.entity.animal.IronGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(IronGolem.class)
public class IronGolemAttributesMixin {
	@ModifyConstant(method = "createAttributes", constant = @Constant(doubleValue = 100.0D))
	private static double configureMaximumHealth(double originalHealth) {
		return ModBalanceConfig.IRON_GOLEM_MAX_HEALTH;
	}

	@ModifyConstant(method = "createAttributes", constant = @Constant(doubleValue = 15.0D))
	private static double configureAttackDamage(double originalDamage) {
		return ModBalanceConfig.IRON_GOLEM_ATTACK_DAMAGE;
	}
}
