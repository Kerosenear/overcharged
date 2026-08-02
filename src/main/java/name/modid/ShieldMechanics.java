package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ShieldMechanics {
	private static final ResourceLocation HEAVY_SHIELD_SPEED_ID = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"heavy_shield_speed"
	);
	private static final AttributeModifier HEAVY_SHIELD_SPEED_MODIFIER = new AttributeModifier(
		HEAVY_SHIELD_SPEED_ID,
		-0.20D,
		AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
	);

	private ShieldMechanics() {
	}

	public static void tick(ServerPlayer player) {
		boolean holdsHeavyShield = player.getMainHandItem().is(Overcharged.HEAVY_SHIELD)
			|| player.getOffhandItem().is(Overcharged.HEAVY_SHIELD);
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			if (holdsHeavyShield && speed.getModifier(HEAVY_SHIELD_SPEED_ID) == null) {
				speed.addTransientModifier(HEAVY_SHIELD_SPEED_MODIFIER);
			} else if (!holdsHeavyShield) {
				speed.removeModifier(HEAVY_SHIELD_SPEED_ID);
			}
		}
		if (!holdsHeavyShield || player.isCreative() || player.isSpectator()) {
			return;
		}
		for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, new AABB(player.blockPosition()).inflate(16.0D))) {
			if (mob.getType().getCategory() == MobCategory.MONSTER && mob.getTarget() != player) {
				mob.setTarget(player);
			}
		}
	}

	public static boolean isHeavyShieldRaised(Player player) {
		return player.isUsingItem()
			&& player.getUseItem().is(Overcharged.HEAVY_SHIELD)
			&& player.getTicksUsingItem() >= 20;
	}

	public static boolean blocksHeavyShieldAttack(Player player, Vec3 sourcePosition) {
		Vec3 directionToSource = sourcePosition.subtract(player.position()).normalize();
		return player.getLookAngle().dot(directionToSource) > -0.5D;
	}
}
