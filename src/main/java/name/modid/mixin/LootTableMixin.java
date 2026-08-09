package name.modid.mixin;

import name.modid.CopperContent;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LootTable.class)
public class LootTableMixin {
	@Inject(method = "fill", at = @At("RETURN"))
	private void removeIronArmorFromOverworldContainers(
		Container container,
		LootParams lootParams,
		long seed,
		CallbackInfo callbackInfo
	) {
		if (!lootParams.getLevel().dimension().equals(Level.OVERWORLD)) {
			return;
		}

		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			ItemStack stack = container.getItem(slot);
			if (CopperContent.isCopperItem(stack)
				|| stack.is(Items.IRON_HELMET)
				|| stack.is(Items.IRON_CHESTPLATE)
				|| stack.is(Items.IRON_LEGGINGS)
				|| stack.is(Items.IRON_BOOTS)
				|| stack.is(Items.LEATHER_HELMET)
				|| stack.is(Items.LEATHER_CHESTPLATE)
				|| stack.is(Items.LEATHER_LEGGINGS)
				|| stack.is(Items.LEATHER_BOOTS)
				|| stack.is(Items.OBSIDIAN)
				|| stack.is(Items.CRYING_OBSIDIAN)
				|| stack.is(Items.GRINDSTONE)) {
				container.setItem(slot, ItemStack.EMPTY);
				continue;
			}
			if (stack.is(Items.LAPIS_LAZULI) || stack.is(Items.REDSTONE)) {
				if (lootParams.getLevel().random.nextBoolean()) {
					container.setItem(slot, ItemStack.EMPTY);
				} else {
					stack.setCount(Math.max(1, (stack.getCount() + 1) / 2));
				}
			}
		}
		container.setChanged();
	}
}
