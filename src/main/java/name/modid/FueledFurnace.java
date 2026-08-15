package name.modid;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class FueledFurnace {
	private static final String FUELED_TAG = "OverchargedFueledFurnace";
	public static final int LAVA_BURN_TICKS = 2_500;

	private FueledFurnace() {
	}

	public static boolean isFueled(ItemStack stack) {
		return stack.is(Items.FURNACE)
			&& stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(FUELED_TAG);
	}

	public static ItemStack create() {
		ItemStack fueledFurnace = new ItemStack(Items.FURNACE);
		CustomData.update(DataComponents.CUSTOM_DATA, fueledFurnace, tag -> tag.putBoolean(FUELED_TAG, true));
		fueledFurnace.set(DataComponents.CUSTOM_NAME, Component.literal("Furnace (Fueled)"));
		fueledFurnace.set(DataComponents.MAX_STACK_SIZE, 1);
		return fueledFurnace;
	}
}
