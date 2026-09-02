package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Central definition of tool types intentionally removed from the game. */
public final class DisabledTools {
	private DisabledTools() {
	}

	public static boolean isShovel(ItemStack stack) {
		return stack.is(Items.WOODEN_SHOVEL)
			|| stack.is(Items.STONE_SHOVEL)
			|| stack.is(Items.IRON_SHOVEL)
			|| stack.is(Items.GOLDEN_SHOVEL)
			|| stack.is(Items.DIAMOND_SHOVEL)
			|| stack.is(Items.NETHERITE_SHOVEL);
	}

	public static boolean isNonIronHoe(ItemStack stack) {
		return stack.is(Items.WOODEN_HOE)
			|| stack.is(Items.STONE_HOE)
			|| stack.is(Items.GOLDEN_HOE)
			|| stack.is(Items.DIAMOND_HOE)
			|| stack.is(Items.NETHERITE_HOE);
	}

	public static boolean isShovelRecipe(ResourceLocation recipeId) {
		if (!recipeId.getNamespace().equals("minecraft")) {
			return false;
		}
		return recipeId.getPath().equals("wooden_shovel")
			|| recipeId.getPath().equals("stone_shovel")
			|| recipeId.getPath().equals("iron_shovel")
			|| recipeId.getPath().equals("golden_shovel")
			|| recipeId.getPath().equals("diamond_shovel")
			|| recipeId.getPath().equals("netherite_shovel_smithing");
	}

	public static boolean isNonIronHoeRecipe(ResourceLocation recipeId) {
		if (!recipeId.getNamespace().equals("minecraft")) {
			return false;
		}
		return recipeId.getPath().equals("wooden_hoe")
			|| recipeId.getPath().equals("stone_hoe")
			|| recipeId.getPath().equals("golden_hoe")
			|| recipeId.getPath().equals("diamond_hoe")
			|| recipeId.getPath().equals("netherite_hoe_smithing");
	}

	public static boolean isBundle(ItemStack stack) {
		return stack.is(Items.BUNDLE);
	}

	public static boolean isFishingRod(ItemStack stack) {
		return stack.is(Items.FISHING_ROD);
	}

	public static boolean isBundleRecipe(ResourceLocation recipeId) {
		return recipeId.getNamespace().equals("minecraft") && recipeId.getPath().equals("bundle");
	}

	public static boolean isFishingRodRecipe(ResourceLocation recipeId) {
		return recipeId.getNamespace().equals("minecraft") && recipeId.getPath().equals("fishing_rod");
	}

	public static boolean isFishingEnchantmentBook(ItemStack stack) {
		if (!stack.is(Items.ENCHANTED_BOOK)) {
			return false;
		}
		ItemEnchantments enchantments = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
		return enchantments.keySet().stream().anyMatch(DisabledTools::isFishingEnchantment);
	}

	public static boolean isFishingEnchantment(net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment) {
		return enchantment.unwrapKey()
			.map(key -> key.location().getNamespace().equals("minecraft")
				&& (key.location().getPath().equals("luck_of_the_sea") || key.location().getPath().equals("lure")))
			.orElse(false);
	}
}
