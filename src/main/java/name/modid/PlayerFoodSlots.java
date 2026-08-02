package name.modid;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

public interface PlayerFoodSlots {
	int SLOT_COUNT = 3;

	ItemStack overcharged$getFoodSlot(int slot);

	int overcharged$getFoodTime(int slot);

	int overcharged$getFoodInitialTime(int slot);

	void overcharged$setFoodSlot(int slot, ItemStack stack, int remainingTime);

	void overcharged$setFoodInitialTime(int slot, int initialTime);

	boolean overcharged$tryAddFood(ItemStack stack, FoodProperties properties);

	boolean overcharged$hasAvailableFoodSlot();

	void overcharged$addFood(ItemStack stack, FoodProperties properties);

	boolean overcharged$hasReceivedStartingApple();

	void overcharged$setReceivedStartingApple(boolean receivedStartingApple);

	default int overcharged$getActiveFoodCount() {
		int activeFoods = 0;
		for (int slot = 0; slot < SLOT_COUNT; slot++) {
			if (!overcharged$getFoodSlot(slot).isEmpty() && overcharged$getFoodTime(slot) > 0) {
				activeFoods++;
			}
		}
		return activeFoods;
	}
}
