package name.modid;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

public final class NamedItemEffects {
	private static final ThreadLocal<Boolean> OMNICIDE_DAMAGE = ThreadLocal.withInitial(() -> false);

	private NamedItemEffects() {
	}

	public static boolean isOmnicide(ItemStack stack) {
		return stack.getItem() instanceof AxeItem
			&& stack.has(DataComponents.CUSTOM_NAME)
			&& stack.getHoverName().getString().equalsIgnoreCase("Omnicide");
	}

	public static boolean isTrainingSword(ItemStack stack) {
		return stack.is(Items.WOODEN_SWORD)
			&& stack.has(DataComponents.CUSTOM_NAME)
			&& stack.getHoverName().getString().equalsIgnoreCase("Training Sword");
	}

	public static boolean isEnderSlayer(ItemStack stack) {
		return stack.is(Items.DIAMOND_SWORD)
			&& stack.has(DataComponents.CUSTOM_NAME)
			&& stack.getHoverName().getString().equalsIgnoreCase("Ender Slayer");
	}

	public static boolean hasNamedEffect(ItemStack stack) {
		return isOmnicide(stack) || isTrainingSword(stack) || isEnderSlayer(stack);
	}

	public static String getNamedEffectDescription(ItemStack stack) {
		if (isTrainingSword(stack)) {
			return "Infinite durability at the cost of reduced damage";
		}
		if (isEnderSlayer(stack)) {
			return "Deals +3 damage to endermen and endermites; -1 to other mobs";
		}
		return "Every hit does full damage to an additional nearby enemy";
	}

	public static void applyOmnicide(ServerPlayer attacker, LivingEntity hitEntity, float damage) {
		if (OMNICIDE_DAMAGE.get() || damage <= 0.0F || !isOmnicide(attacker.getMainHandItem())) {
			return;
		}
		LivingEntity additionalTarget = attacker.serverLevel()
			.getEntitiesOfClass(LivingEntity.class, new AABB(hitEntity.blockPosition()).inflate(3.0D), candidate ->
				candidate != attacker && candidate != hitEntity && candidate.isAlive() && attacker.canAttack(candidate)
			)
			.stream()
			.findFirst()
			.orElse(null);
		if (additionalTarget == null) {
			return;
		}
		OMNICIDE_DAMAGE.set(true);
		try {
			DamageSource source = attacker.damageSources().playerAttack(attacker);
			additionalTarget.hurt(source, damage);
		} finally {
			OMNICIDE_DAMAGE.set(false);
		}
	}
}
