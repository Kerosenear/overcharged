package name.modid;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

public final class PotionContainers {
	private static final int FIRE_RESISTANCE_VIAL_YIELD = 3;
	private static final int POISON_SPLASH_YIELD = 2;

	private PotionContainers() {
	}

	public static void normalizeBrewingResults(ItemStack[] slots) {
		for (int slot = 0; slot < slots.length; slot++) {
			slots[slot] = normalizeBrewingResult(slots[slot]);
		}
	}

	public static ItemStack normalizeBrewingResult(ItemStack stack) {
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		if (contents == null) {
			return stack;
		}
		if (isFireResistance(contents) && !stack.is(Overcharged.POTION_VIAL)) {
			return copyAs(stack, Overcharged.POTION_VIAL, stack.getCount() * FIRE_RESISTANCE_VIAL_YIELD);
		}
		if (isSwiftness(contents) && !stack.is(Overcharged.SWIFTNESS_POTION_VIAL)) {
			return copyAs(stack, Overcharged.SWIFTNESS_POTION_VIAL, stack.getCount() * FIRE_RESISTANCE_VIAL_YIELD);
		}
		if (isPoison(contents) && !stack.is(Items.SPLASH_POTION)) {
			return copyAs(stack, Items.SPLASH_POTION, stack.getCount() * POISON_SPLASH_YIELD);
		}
		if (isWither(contents) && !stack.is(Items.SPLASH_POTION)) {
			return copyAs(stack, Items.SPLASH_POTION, stack.getCount() * POISON_SPLASH_YIELD);
		}
		if (isWind(contents) && !stack.is(Items.SPLASH_POTION)) {
			return copyAs(stack, Items.SPLASH_POTION, stack.getCount() * POISON_SPLASH_YIELD);
		}
		if (isRegeneration(contents) && !stack.is(Overcharged.REFILLABLE_REGENERATION_POTION)) {
			return copyAs(stack, Overcharged.REFILLABLE_REGENERATION_POTION, stack.getCount());
		}
		return stack;
	}

	public static boolean isPotionContainer(ItemStack stack) {
		return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)
			|| stack.is(Overcharged.POTION_VIAL) || stack.is(Overcharged.SWIFTNESS_POTION_VIAL)
			|| stack.is(Overcharged.REFILLABLE_REGENERATION_POTION);
	}

	public static boolean isEmptyRefillableBottle(ItemStack stack) {
		return stack.is(Overcharged.EMPTY_REFILLABLE_POTION_BOTTLE);
	}

	public static ItemStack createRefilledRegenerationPotion() {
		return PotionContents.createItemStack(Overcharged.REFILLABLE_REGENERATION_POTION, Potions.REGENERATION);
	}

	private static ItemStack copyAs(ItemStack source, net.minecraft.world.item.Item item, int count) {
		ItemStack result = new ItemStack(item, count);
		result.set(DataComponents.POTION_CONTENTS, source.get(DataComponents.POTION_CONTENTS));
		return result;
	}

	private static boolean isFireResistance(PotionContents contents) {
		return contents.is(Potions.FIRE_RESISTANCE) || contents.is(Potions.LONG_FIRE_RESISTANCE);
	}

	private static boolean isPoison(PotionContents contents) {
		return contents.is(Potions.POISON) || contents.is(Potions.LONG_POISON) || contents.is(Potions.STRONG_POISON);
	}

	private static boolean isWither(PotionContents contents) {
		return contents.potion().map(potion -> potion.is(Overcharged.POTION_OF_WITHER)).orElse(false);
	}

	private static boolean isWind(PotionContents contents) {
		return contents.potion().map(potion -> potion.is(Overcharged.POTION_OF_WIND)).orElse(false);
	}

	private static boolean isRegeneration(PotionContents contents) {
		return contents.is(Potions.REGENERATION) || contents.is(Potions.LONG_REGENERATION)
			|| contents.is(Potions.STRONG_REGENERATION);
	}

	private static boolean isSwiftness(PotionContents contents) {
		return contents.is(Potions.SWIFTNESS) || contents.is(Potions.LONG_SWIFTNESS)
			|| contents.is(Potions.STRONG_SWIFTNESS);
	}
}
