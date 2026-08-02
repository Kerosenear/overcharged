package name.modid.mixin;

import name.modid.TableOnlyRecipes;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CrafterBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(CrafterBlock.class)
public class CrafterBlockMixin {
	@Inject(method = "getPotentialResults", at = @At("RETURN"), cancellable = true)
	private static void blockTableOnlyRecipes(
		Level level,
		CraftingInput input,
		CallbackInfoReturnable<Optional<RecipeHolder<CraftingRecipe>>> callbackInfo
	) {
		Optional<RecipeHolder<CraftingRecipe>> result = callbackInfo.getReturnValue();
		if (result.isPresent() && TableOnlyRecipes.contains(result.get().id())) {
			callbackInfo.setReturnValue(Optional.empty());
		}
	}
}
