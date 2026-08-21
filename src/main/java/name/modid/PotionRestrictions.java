package name.modid;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.Potions;

public final class PotionRestrictions {
	private PotionRestrictions() {
	}

	public static boolean isBlockedBrewingIngredient(ItemStack stack) {
		return stack.is(Items.GLOWSTONE_DUST)
			|| stack.is(Items.REDSTONE)
			|| stack.is(Items.GUNPOWDER)
			|| stack.is(Items.DRAGON_BREATH);
	}

	public static boolean isBlockedPotion(ItemStack stack) {
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		return contents != null && (
			contents.is(Potions.MUNDANE)
				|| contents.is(Potions.THICK)
				|| contents.is(Potions.LEAPING)
				|| contents.is(Potions.LONG_LEAPING)
				|| contents.is(Potions.STRONG_LEAPING)
		);
	}

	public static boolean isBlockedBasePotionRecipe(ItemStack potion, ItemStack ingredient) {
		PotionContents contents = potion.get(DataComponents.POTION_CONTENTS);
		return contents != null
			&& contents.is(Potions.AWKWARD)
			&& ingredient.is(Items.RABBIT_FOOT);
	}

	public static boolean createsBlockedPotion(PotionBrewing brewing, ItemStack potion, ItemStack ingredient) {
		return isBlockedPotion(brewing.mix(ingredient, potion));
	}
}
