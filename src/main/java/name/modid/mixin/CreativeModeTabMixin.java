package name.modid.mixin;

import name.modid.CopperContent;
import name.modid.DisabledTools;
import name.modid.PotionRestrictions;
import java.util.Collection;
import java.util.Set;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeTab.class)
public class CreativeModeTabMixin {
	@Shadow @Final private Collection<ItemStack> displayItems;
	@Shadow @Final private Set<ItemStack> displayItemsSearchTab;

	@Inject(method = "buildContents", at = @At("TAIL"))
	private void removeDisabledItemsFromCreativeMenu(CreativeModeTab.ItemDisplayParameters parameters, CallbackInfo callbackInfo) {
		displayItems.removeIf(CreativeModeTabMixin::isDisabledItem);
		displayItemsSearchTab.removeIf(CreativeModeTabMixin::isDisabledItem);
	}

	private static boolean isDisabledItem(ItemStack stack) {
		return DisabledTools.isShovel(stack)
			|| DisabledTools.isNonIronHoe(stack)
			|| DisabledTools.isBundle(stack)
			|| DisabledTools.isFishingRod(stack)
			|| DisabledTools.isFishingEnchantmentBook(stack)
			|| PotionRestrictions.isBlockedPotion(stack)
			|| CopperContent.isCopperItem(stack)
			|| stack.is(Items.TOTEM_OF_UNDYING)
			|| stack.is(Items.COAL)
			|| stack.is(Items.CHARCOAL)
			|| stack.is(Items.COAL_BLOCK)
			|| stack.is(Items.COAL_ORE)
			|| stack.is(Items.DEEPSLATE_COAL_ORE)
			|| stack.is(Items.SMOKER)
			|| stack.is(Items.BLAST_FURNACE)
			|| stack.is(Items.POWERED_RAIL)
			|| stack.is(Items.FURNACE_MINECART)
			|| stack.is(Items.GRINDSTONE)
			|| stack.is(Items.RABBIT_HIDE);
	}
}
