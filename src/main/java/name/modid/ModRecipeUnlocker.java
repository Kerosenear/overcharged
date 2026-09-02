package name.modid;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class ModRecipeUnlocker {
	private static final Set<String> MODIFIED_VANILLA_RECIPES = Set.of(
		"minecraft:crafting_table",
		"minecraft:flint_and_steel",
		"minecraft:iron_helmet",
		"minecraft:iron_chestplate",
		"minecraft:iron_leggings",
		"minecraft:iron_boots"
	);
	private static int tickCounter;

	private ModRecipeUnlocker() {
	}

	public static void tick(MinecraftServer server) {
		if (++tickCounter < 20) {
			return;
		}
		tickCounter = 0;

		List<RecipeHolder<CraftingRecipe>> allCraftingRecipes = server.getRecipeManager()
			.getAllRecipesFor(RecipeType.CRAFTING);
		List<RecipeHolder<CraftingRecipe>> modRecipes = allCraftingRecipes
			.stream()
			.filter(holder ->
				holder.id().getNamespace().equals(Overcharged.MOD_ID)
					|| MODIFIED_VANILLA_RECIPES.contains(holder.id().toString()))
			.toList();

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Set<String> knownItems = ((KnownItemsHolder) player).overcharged$getKnownItems();
			rememberInventoryItems(player, knownItems);

			List<RecipeHolder<?>> unlocked = new ArrayList<>();
			for (RecipeHolder<CraftingRecipe> holder : modRecipes) {
				if (!holder.value().isSpecial() && knowsEveryIngredient(holder.value(), knownItems)) {
					unlocked.add(holder);
				}
			}
			if (!unlocked.isEmpty()) {
				player.awardRecipes(unlocked);
			}
			ServerPlayNetworking.send(player, new RecipeGatewayPayload(
				findGatewayRecipes(player, allCraftingRecipes, knownItems)
			));
		}
	}

	private static List<ResourceLocation> findGatewayRecipes(
		ServerPlayer player,
		List<RecipeHolder<CraftingRecipe>> unlockableRecipes,
		Set<String> knownItems
	) {
		List<ResourceLocation> gateways = new ArrayList<>();
		for (RecipeHolder<CraftingRecipe> candidate : player.server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
			if (!player.getRecipeBook().contains(candidate) || candidate.value().isSpecial()) {
				continue;
			}
			ItemStack result = candidate.value().getResultItem(player.registryAccess());
			if (result.isEmpty()) {
				continue;
			}
			String resultId = BuiltInRegistries.ITEM.getKey(result.getItem()).toString();
			if (knownItems.contains(resultId)) {
				continue;
			}
			Set<String> hypotheticalKnownItems = new java.util.HashSet<>(knownItems);
			hypotheticalKnownItems.add(resultId);
			boolean unlocksAnotherRecipe = unlockableRecipes.stream().anyMatch(target ->
				!player.getRecipeBook().contains(target)
					&& !target.value().isSpecial()
					&& knowsEveryIngredient(target.value(), hypotheticalKnownItems)
			);
			if (unlocksAnotherRecipe) {
				gateways.add(candidate.id());
			}
		}
		return List.copyOf(gateways);
	}

	private static void rememberInventoryItems(ServerPlayer player, Set<String> knownItems) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.isEmpty()) {
				knownItems.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
			}
		}
	}

	private static boolean knowsEveryIngredient(CraftingRecipe recipe, Set<String> knownItems) {
		boolean hasIngredient = false;
		for (Ingredient ingredient : recipe.getIngredients()) {
			if (ingredient.isEmpty()) {
				continue;
			}
			hasIngredient = true;
			boolean known = false;
			for (ItemStack matchingStack : ingredient.getItems()) {
				String itemId = BuiltInRegistries.ITEM.getKey(matchingStack.getItem()).toString();
				if (knownItems.contains(itemId)) {
					known = true;
					break;
				}
			}
			if (!known) {
				return false;
			}
		}
		return hasIngredient;
	}
}
