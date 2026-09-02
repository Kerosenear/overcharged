package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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

	public static boolean isBundle(ItemStack stack) {
		return stack.is(Items.BUNDLE);
	}

	public static boolean isBundleRecipe(ResourceLocation recipeId) {
		return recipeId.getNamespace().equals("minecraft") && recipeId.getPath().equals("bundle");
	}

}
