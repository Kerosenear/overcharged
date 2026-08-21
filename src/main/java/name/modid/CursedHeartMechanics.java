package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Single source of truth for all cursed health.  Every source contributes only
 * to {@link #lockedHealth(LivingEntity)}; this class owns the sole max-health
 * modifier.  That prevents one curse source from changing the value of another.
 */
public final class CursedHeartMechanics {
	public static final float FRAGILITY_HEALTH_PER_LEVEL = 2.0F;
	public static final float DESOLATION_HEALTH_PER_LEVEL = 10.0F;
	public static final float DESOLATOR_HEALTH = 2.0F;
	public static final float ON_A_BRINK_THRESHOLD = 18.0F;
	private static final float MINIMUM_UNCURSED_HEALTH = 2.0F;
	private static final ResourceLocation LOCKED_HEALTH_MODIFIER = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID, "cursed_heart_locked_health"
	);
	private static final ResourceLocation CAPACITY_MODIFIER = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID, "cursed_heart_capacity"
	);

	private CursedHeartMechanics() {
	}

	public static float lockedHealth(LivingEntity entity) {
		return fragilityLockedHealth(entity) + desolationLockedHealth(entity) + desolatorLockedHealth(entity);
	}

	public static float fragilityLockedHealth(LivingEntity entity) {
		return CurseOfFragilityEnchantment.equippedLevel(entity) * FRAGILITY_HEALTH_PER_LEVEL;
	}

	public static float desolationLockedHealth(LivingEntity entity) {
		var desolation = entity.getEffect(Overcharged.DESOLATION_EFFECT);
		return desolation == null ? 0.0F : DESOLATION_HEALTH_PER_LEVEL * (desolation.getAmplifier() + 1);
	}

	public static float desolatorLockedHealth(LivingEntity entity) {
		return NamedItemEffects.desolatorCount(entity) * DESOLATOR_HEALTH;
	}

	/**
	 * Keeps one normal heart available even after the usual twenty health points
	 * are fully cursed.  The capacity is based on the player's uncursed maximum,
	 * so external max-health bonuses retain their normal behaviour.
	 */
	public static void tick(ServerPlayer player) {
		AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth == null) {
			return;
		}
		// Temporarily remove our own modifiers to measure the real, uncursed
		// maximum.  This includes any vanilla or modded health bonus.
		maxHealth.removeModifier(LOCKED_HEALTH_MODIFIER);
		maxHealth.removeModifier(CAPACITY_MODIFIER);
		double uncursedMaximum = maxHealth.getValue();
		double lockedHealth = lockedHealth(player);
		double capacity = Math.max(0.0D, lockedHealth - (uncursedMaximum - MINIMUM_UNCURSED_HEALTH));
		setAdditiveModifier(maxHealth, LOCKED_HEALTH_MODIFIER, -lockedHealth);
		setAdditiveModifier(maxHealth, CAPACITY_MODIFIER, capacity);
		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	private static void setAdditiveModifier(AttributeInstance attribute, ResourceLocation id, double amount) {
		AttributeModifier current = attribute.getModifier(id);
		if (current != null && current.amount() != amount) {
			attribute.removeModifier(id);
			current = null;
		}
		if (amount != 0.0D && current == null) {
			attribute.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
		}
	}
}
