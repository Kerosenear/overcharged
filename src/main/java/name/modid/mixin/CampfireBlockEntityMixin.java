package name.modid.mixin;

import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(CampfireBlockEntity.class)
public class CampfireBlockEntityMixin {
	@ModifyVariable(method = "placeFood", at = @At("HEAD"), argsOnly = true)
	private int cookFoodOnNextTick(int cookingTime) {
		return 1;
	}
}
