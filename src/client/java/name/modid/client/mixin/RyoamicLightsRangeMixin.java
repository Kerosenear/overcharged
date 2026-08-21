package name.modid.client.mixin;

import name.modid.FoodSpecialEffects;
import name.modid.FireflyEnchantment;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.thinkingstudio.ryoamiclights.DynamicLightSource;

@Pseudo
@Mixin(targets = "org.thinkingstudio.ryoamiclights.RyoamicLights", remap = false)
public class RyoamicLightsRangeMixin {
	private static final double EXTENDED_LIGHT_RADIUS = 10.0D;

	@ModifyConstant(
		method = "maxDynamicLightLevel",
		constant = @Constant(doubleValue = 60.0625D),
		remap = false
	)
	private static double extendSpecialLightDistance(
		double originalDistanceSquared,
		BlockPos position,
		DynamicLightSource source,
		double currentLightLevel
	) {
		return isExtendedSource(source) ? EXTENDED_LIGHT_RADIUS * EXTENDED_LIGHT_RADIUS : originalDistanceSquared;
	}

	@ModifyConstant(
		method = "maxDynamicLightLevel",
		constant = @Constant(doubleValue = 7.75D),
		remap = false
	)
	private static double extendSpecialLightFalloff(
		double originalRadius,
		BlockPos position,
		DynamicLightSource source,
		double currentLightLevel
	) {
		return isExtendedSource(source) ? EXTENDED_LIGHT_RADIUS : originalRadius;
	}

	private static boolean isExtendedSource(DynamicLightSource source) {
		if (!((Object) source instanceof Player player)) {
			return false;
		}
		return FoodSpecialEffects.playerEmitsLight(player)
			|| player.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET)
			|| FireflyEnchantment.isActive(player);
	}
}
