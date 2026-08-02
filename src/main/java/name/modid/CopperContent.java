package name.modid;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/** Centralizes the definition of content that belongs to Minecraft's copper set. */
public final class CopperContent {
	private CopperContent() {
	}

	public static boolean isCopperItem(ItemStack stack) {
		return isCopperItem(stack.getItem());
	}

	public static boolean isCopperItem(Item item) {
		ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
		return id != null
			&& id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)
			&& id.getPath().contains("copper");
	}

	public static boolean usesCopper(Recipe<?> recipe) {
		for (Ingredient ingredient : recipe.getIngredients()) {
			for (ItemStack matchingStack : ingredient.getItems()) {
				if (isCopperItem(matchingStack)) {
					return true;
				}
			}
		}
		return false;
	}
}
