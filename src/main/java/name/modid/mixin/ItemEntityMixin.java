package name.modid.mixin;

import name.modid.EnchantingTableRitual;
import name.modid.CopperContent;
import name.modid.DisabledTools;
import name.modid.HomePortalLinks;
import name.modid.InjectionManager;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public class ItemEntityMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void discardDisabledItems(CallbackInfo callbackInfo) {
		ItemEntity itemEntity = (ItemEntity) (Object) this;
		ItemStack stack = itemEntity.getItem();
		if (stack.is(Items.RABBIT_HIDE)) {
			itemEntity.setItem(stack.transmuteCopy(Items.LEATHER, stack.getCount()));
			stack = itemEntity.getItem();
		}
		if (DisabledTools.isShovel(stack)
			|| DisabledTools.isNonIronHoe(stack)
			|| DisabledTools.isBundle(stack)
			|| CopperContent.isCopperItem(stack)
			|| stack.is(Items.TOTEM_OF_UNDYING)
			|| stack.is(Items.COAL)
			|| stack.is(Items.CHARCOAL)
			|| stack.is(Items.GRINDSTONE)) {
			itemEntity.discard();
			callbackInfo.cancel();
			return;
		}

		if (stack.is(Items.BOOK) && itemEntity.tickCount % 5 == 0 && EnchantingTableRitual.tryActivate(itemEntity)) {
			callbackInfo.cancel();
			return;
		}

		if (itemEntity.tickCount % 5 == 0 && HomePortalLinks.tryActivate(itemEntity)) {
			callbackInfo.cancel();
			return;
		}

		if (InjectionManager.tryInject(itemEntity)) {
			callbackInfo.cancel();
		}
	}
}
