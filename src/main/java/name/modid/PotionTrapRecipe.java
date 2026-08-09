package name.modid;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class PotionTrapRecipe extends CustomRecipe {
	public PotionTrapRecipe(CraftingBookCategory category) {
		super(category);
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		boolean foundTrap = false;
		boolean foundPotion = false;
		for (int slot = 0; slot < input.size(); slot++) {
			ItemStack stack = input.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			if (!foundTrap && stack.is(Overcharged.POTION_TRAP) && stack.get(DataComponents.POTION_CONTENTS) == null) {
				foundTrap = true;
			} else if (!foundPotion && isPotion(stack)) {
				foundPotion = true;
			} else {
				return false;
			}
		}
		return foundTrap && foundPotion;
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider provider) {
		for (int slot = 0; slot < input.size(); slot++) {
			ItemStack stack = input.getItem(slot);
			if (isPotion(stack)) {
				PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
				if (contents != null) {
					ItemStack result = new ItemStack(Overcharged.POTION_TRAP);
					result.set(DataComponents.POTION_CONTENTS, contents);
					return result;
				}
			}
		}
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width * height >= 2;
	}

	@Override
	public NonNullList<Ingredient> getIngredients() {
		return NonNullList.of(
			Ingredient.EMPTY,
			Ingredient.of(Overcharged.POTION_TRAP),
			Ingredient.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION)
		);
	}

	@Override
	public ItemStack getResultItem(HolderLookup.Provider provider) {
		return new ItemStack(Overcharged.POTION_TRAP);
	}

	@Override
	public boolean isSpecial() {
		return false;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return Overcharged.POTION_TRAP_RECIPE_SERIALIZER;
	}

	private static boolean isPotion(ItemStack stack) {
		return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
	}
}
