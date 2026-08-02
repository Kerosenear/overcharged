package name.modid.mixin;

import name.modid.PlayerFoodSlots;
import name.modid.FoodBalanceConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
public class FoodDataMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void replaceHungerWithPassiveRegeneration(Player player, CallbackInfo callbackInfo) {
		FoodData foodData = (FoodData) (Object) this;
		foodData.setFoodLevel(20);
		foodData.setSaturation(5.0F);
		foodData.setExhaustion(0.0F);

		PlayerFoodSlots foodSlots = (PlayerFoodSlots) player;
		if (!player.level().isClientSide
			&& foodSlots.overcharged$getActiveFoodCount() > 0
			&& player.tickCount % 20 == 0
			&& player.getHealth() < player.getMaxHealth()) {
			float regeneration = FoodBalanceConfig.getBaseRegeneration();
			for (int slot = 0; slot < PlayerFoodSlots.SLOT_COUNT; slot++) {
				FoodBalanceConfig.FoodSettings settings = FoodBalanceConfig.getSettings(foodSlots.overcharged$getFoodSlot(slot));
				if (settings != null && foodSlots.overcharged$getFoodTime(slot) > 0) {
					regeneration += settings.healthPerSecond();
				}
			}
			player.heal(regeneration);
		}
		callbackInfo.cancel();
	}

	@Inject(method = "addExhaustion", at = @At("HEAD"), cancellable = true)
	private void ignoreExhaustion(float exhaustion, CallbackInfo callbackInfo) {
		callbackInfo.cancel();
	}
}
