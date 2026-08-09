package name.modid;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class ShatteredPearlRecipe extends CustomRecipe {
	public ShatteredPearlRecipe(CraftingBookCategory category) {
		super(category);
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		if (input.width() != 3 || input.height() != 3 || !input.getItem(4).is(Items.ENDER_PEARL)) {
			return false;
		}

		int magmaBlocks = 0;
		for (int slot = 0; slot < input.size(); slot++) {
			if (slot == 4 || input.getItem(slot).isEmpty()) {
				continue;
			}
			if (!input.getItem(slot).is(Items.MAGMA_BLOCK)) {
				return false;
			}
			magmaBlocks++;
		}
		return magmaBlocks == 3;
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider provider) {
		return new ItemStack(Overcharged.SHATTERED_PEARL);
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width >= 3 && height >= 3;
	}

	@Override
	public NonNullList<Ingredient> getIngredients() {
		return NonNullList.of(Ingredient.EMPTY,
			Ingredient.of(Items.ENDER_PEARL),
			Ingredient.of(Items.MAGMA_BLOCK),
			Ingredient.of(Items.MAGMA_BLOCK),
			Ingredient.of(Items.MAGMA_BLOCK)
		);
	}

	@Override
	public ItemStack getResultItem(HolderLookup.Provider provider) {
		return new ItemStack(Overcharged.SHATTERED_PEARL);
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return Overcharged.SHATTERED_PEARL_RECIPE_SERIALIZER;
	}
}
