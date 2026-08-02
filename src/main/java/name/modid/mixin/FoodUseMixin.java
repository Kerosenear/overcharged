package name.modid.mixin;

import name.modid.PlayerFoodSlots;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class FoodUseMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void preventEatingWithoutAvailableSlot(
		Level level,
		Player player,
		InteractionHand hand,
		CallbackInfoReturnable<InteractionResultHolder<ItemStack>> callbackInfo
	) {
		ItemStack stack = (ItemStack) (Object) this;
		if (stack.has(DataComponents.FOOD)
			&& !stack.is(Items.SPIDER_EYE)
			&& !((PlayerFoodSlots) player).overcharged$hasAvailableFoodSlot()) {
			callbackInfo.setReturnValue(InteractionResultHolder.fail(stack));
		}
	}
}
