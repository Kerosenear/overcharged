package name.modid.mixin;

import name.modid.PlayerFoodSlots;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class ServerPlayerFoodSlotsMixin {
	@Inject(method = "restoreFrom", at = @At("TAIL"))
	private void clearFoodSlotsAfterRespawn(
		ServerPlayer oldPlayer,
		boolean keepEverything,
		CallbackInfo callbackInfo
	) {
		PlayerFoodSlots newFoods = (PlayerFoodSlots) this;
		for (int slot = 0; slot < PlayerFoodSlots.SLOT_COUNT; slot++) {
			newFoods.overcharged$setFoodSlot(slot, ItemStack.EMPTY, 0);
		}
	}
}
