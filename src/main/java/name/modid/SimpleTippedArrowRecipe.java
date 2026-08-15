package name.modid;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class SimpleTippedArrowRecipe extends CustomRecipe {
	public SimpleTippedArrowRecipe(CraftingBookCategory category) {
		super(category);
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		if (input.width() != 3 || input.height() != 3 || !isPoisonPotion(input.getItem(4))) {
			return false;
		}
		for (int slot = 0; slot < input.size(); slot++) {
			if (slot != 4 && !input.getItem(slot).is(Overcharged.SIMPLE_ARROW)) {
				return false;
			}
		}
		return true;
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider provider) {
		ItemStack result = new ItemStack(Overcharged.TIPPED_SIMPLE_ARROW, 8);
		result.set(DataComponents.POTION_CONTENTS, input.getItem(4).get(DataComponents.POTION_CONTENTS));
		return result;
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width >= 3 && height >= 3;
	}

	@Override
	public NonNullList<Ingredient> getIngredients() {
		return NonNullList.of(Ingredient.EMPTY, Ingredient.of(Overcharged.SIMPLE_ARROW), Ingredient.of(Items.POTION));
	}

	@Override
	public ItemStack getResultItem(HolderLookup.Provider provider) {
		return new ItemStack(Overcharged.TIPPED_SIMPLE_ARROW, 8);
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return Overcharged.SIMPLE_TIPPED_ARROW_RECIPE_SERIALIZER;
	}

	private static boolean isPoisonPotion(ItemStack stack) {
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		return contents != null && (contents.is(Potions.POISON) || contents.is(Potions.LONG_POISON) || contents.is(Potions.STRONG_POISON));
	}
}
