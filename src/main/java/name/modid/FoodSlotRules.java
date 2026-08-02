package name.modid;

import net.minecraft.world.food.FoodProperties;

public final class FoodSlotRules {
	private static final int MINIMUM_DURATION = 5 * 60 * 20;
	private static final int MAXIMUM_DURATION = 40 * 60 * 20;

	private FoodSlotRules() {
	}

	public static int durationFor(FoodProperties properties) {
		float durationScale = Math.min(1.0F, Math.max(0.0F, (properties.nutrition() - 1) / 9.0F));
		return MINIMUM_DURATION + Math.round((MAXIMUM_DURATION - MINIMUM_DURATION) * durationScale);
	}

	public static int durationMinutes(FoodProperties properties) {
		return Math.round(durationFor(properties) / 1200.0F);
	}

}
