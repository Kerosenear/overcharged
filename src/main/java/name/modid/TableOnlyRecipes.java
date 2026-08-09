package name.modid;

import net.minecraft.resources.ResourceLocation;

import java.util.Set;

public final class TableOnlyRecipes {
	private static final Set<ResourceLocation> RECIPE_IDS = Set.of(
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "iron_helmet_part"),
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "iron_chestplate_part"),
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "iron_leggings_part"),
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "iron_boots_part"),
		ResourceLocation.withDefaultNamespace("anvil"),
		ResourceLocation.withDefaultNamespace("iron_helmet"),
		ResourceLocation.withDefaultNamespace("iron_chestplate"),
		ResourceLocation.withDefaultNamespace("iron_leggings"),
		ResourceLocation.withDefaultNamespace("iron_boots")
	);

	private TableOnlyRecipes() {
	}

	public static boolean contains(ResourceLocation recipeId) {
		return RECIPE_IDS.contains(recipeId);
	}
}
