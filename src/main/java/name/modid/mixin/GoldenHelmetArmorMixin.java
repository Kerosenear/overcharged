package name.modid.mixin;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ArmorItem.class)
public class GoldenHelmetArmorMixin {
	@Inject(method = "getDefaultAttributeModifiers", at = @At("HEAD"), cancellable = true)
	private void removeGoldenHelmetArmor(CallbackInfoReturnable<ItemAttributeModifiers> callbackInfo) {
		if ((Object) this == Items.GOLDEN_HELMET) {
			callbackInfo.setReturnValue(ItemAttributeModifiers.EMPTY);
		}
	}
}
