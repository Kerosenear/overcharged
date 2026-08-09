package name.modid.mixin;

import name.modid.NamedItemEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class WoodenToolDurabilityMixin {
	@ModifyVariable(
		method = "hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V",
		at = @At("HEAD"),
		argsOnly = true,
		ordinal = 0
	)
	private int preventTrainingSwordDamage(int damage) {
		return NamedItemEffects.isTrainingSword((ItemStack) (Object) this) ? 0 : damage;
	}

	@Inject(method = "getMaxDamage", at = @At("HEAD"), cancellable = true)
	private void setWoodenToolDurability(CallbackInfoReturnable<Integer> callbackInfo) {
		ItemStack stack = (ItemStack) (Object) this;
		if (stack.is(Items.WOODEN_SWORD)) {
			callbackInfo.setReturnValue(15);
		} else if (stack.is(Items.WOODEN_PICKAXE)
			|| stack.is(Items.WOODEN_AXE)
			|| stack.is(Items.WOODEN_SHOVEL)
			|| stack.is(Items.WOODEN_HOE)) {
			callbackInfo.setReturnValue(12);
		}
	}
}
