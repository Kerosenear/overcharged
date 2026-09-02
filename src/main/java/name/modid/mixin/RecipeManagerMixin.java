package name.modid.mixin;

import name.modid.CopperContent;
import name.modid.DisabledTools;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.List;

@Mixin(RecipeManager.class)
public class RecipeManagerMixin {
	@ModifyVariable(method = "replaceRecipes", at = @At("HEAD"), argsOnly = true)
	private Iterable<RecipeHolder<?>> removeCopperRecipes(Iterable<RecipeHolder<?>> recipes) {
		List<RecipeHolder<?>> filtered = new ArrayList<>();
		for (RecipeHolder<?> recipe : recipes) {
			if (!DisabledTools.isShovelRecipe(recipe.id())
				&& !DisabledTools.isNonIronHoeRecipe(recipe.id())
				&& !DisabledTools.isBundleRecipe(recipe.id())
				&& !DisabledTools.isFishingRodRecipe(recipe.id())
				&& !CopperContent.usesCopper(recipe.value())
				&& !"minecraft:grindstone".equals(recipe.id().toString())) {
				filtered.add(recipe);
			}
		}
		return filtered;
	}
}
