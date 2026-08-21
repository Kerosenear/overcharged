package name.modid.mixin;

import name.modid.ValuableStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public class ItemEntityValuablesMixin {
	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void collectValuables(Player player, CallbackInfo callbackInfo) {
		ItemEntity itemEntity = (ItemEntity) (Object) this;
		if (player instanceof ServerPlayer serverPlayer && ValuableStorage.collect(serverPlayer, itemEntity.getItem())) {
			itemEntity.discard();
			callbackInfo.cancel();
		}
	}
}
