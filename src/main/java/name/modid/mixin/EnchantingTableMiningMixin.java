package name.modid.mixin;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.world.item.Item.class)
public class EnchantingTableMiningMixin {
	@Inject(method = "isCorrectToolForDrops", at = @At("HEAD"), cancellable = true)
	private void allowStonePickaxeForEnchantingTables(
		ItemStack stack,
		BlockState state,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if (state.is(Blocks.ENCHANTING_TABLE)
			&& stack.is(ItemTags.PICKAXES)
			&& stack.getItem() instanceof TieredItem tool
			&& tool.getTier() != Tiers.WOOD
			&& tool.getTier() != Tiers.GOLD) {
			callbackInfo.setReturnValue(true);
		}
	}
}
