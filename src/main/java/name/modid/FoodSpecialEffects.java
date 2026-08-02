package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

public final class FoodSpecialEffects {
	private static final ResourceLocation RABBIT_SPEED_ID = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"cooked_rabbit_speed"
	);
	private static final AttributeModifier RABBIT_SPEED_MODIFIER = new AttributeModifier(
		RABBIT_SPEED_ID,
		0.10D,
		AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
	);
	private FoodSpecialEffects() {
	}

	public static boolean grantsSatiation(ServerPlayer player) {
		return hasActiveDescription(player, "Grants Satiation effect");
	}

	public static void tick(ServerPlayer player) {
		AttributeInstance movementSpeed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (movementSpeed == null) {
			return;
		}
		if (hasActiveDescription(player, "Grants speed bonus")) {
			if (movementSpeed.getModifier(RABBIT_SPEED_ID) == null) {
				movementSpeed.addTransientModifier(RABBIT_SPEED_MODIFIER);
			}
		} else {
			movementSpeed.removeModifier(RABBIT_SPEED_ID);
		}
	}

	public static boolean playerEmitsLight(Player player) {
		return player.hasEffect(Overcharged.ILLUMINATION_EFFECT)
			|| hasActiveDescription(player, "Player emits light");
	}

	public static int getLightFoodDuration(Player player) {
		PlayerFoodSlots foodSlots = (PlayerFoodSlots) player;
		int duration = 0;
		for (int slot = 0; slot < PlayerFoodSlots.SLOT_COUNT; slot++) {
			ItemStack stack = foodSlots.overcharged$getFoodSlot(slot);
			FoodBalanceConfig.FoodSettings settings = FoodBalanceConfig.getSettings(stack);
			if (settings != null && settings.effects().contains("Player emits light")) {
				duration = Math.max(duration, foodSlots.overcharged$getFoodTime(slot));
			}
		}
		return duration;
	}

	private static boolean hasActiveDescription(Player player, String description) {
		PlayerFoodSlots foodSlots = (PlayerFoodSlots) player;
		for (int slot = 0; slot < PlayerFoodSlots.SLOT_COUNT; slot++) {
			ItemStack stack = foodSlots.overcharged$getFoodSlot(slot);
			FoodBalanceConfig.FoodSettings settings = FoodBalanceConfig.getSettings(stack);
			if (foodSlots.overcharged$getFoodTime(slot) > 0
				&& settings != null
				&& settings.effects().contains(description)) {
				return true;
			}
		}
		return false;
	}
}
