package name.modid;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class PlayerInventoryRows {
	public static final int ACTIVE_ITEM_SLOTS = 27;
	private static final int VANILLA_ITEM_SLOTS = 36;

	private PlayerInventoryRows() {
	}

	public static void enforce(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		boolean changed = false;
		for (int slot = ACTIVE_ITEM_SLOTS; slot < VANILLA_ITEM_SLOTS; slot++) {
			ItemStack hiddenStack = inventory.getItem(slot);
			if (hiddenStack.isEmpty()) {
				continue;
			}

			ItemStack remaining = hiddenStack.copy();
			moveIntoVisibleSlots(inventory, remaining);
			inventory.setItem(slot, ItemStack.EMPTY);
			if (!remaining.isEmpty()) {
				player.drop(remaining, false);
			}
			changed = true;
		}

		if (changed) {
			inventory.setChanged();
		}
	}

	private static void moveIntoVisibleSlots(Inventory inventory, ItemStack remaining) {
		for (int slot = 0; slot < ACTIVE_ITEM_SLOTS && !remaining.isEmpty(); slot++) {
			ItemStack visibleStack = inventory.getItem(slot);
			if (!ItemStack.isSameItemSameComponents(visibleStack, remaining)) {
				continue;
			}
			int moved = Math.min(remaining.getCount(), visibleStack.getMaxStackSize() - visibleStack.getCount());
			if (moved > 0) {
				visibleStack.grow(moved);
				remaining.shrink(moved);
			}
		}

		for (int slot = 0; slot < ACTIVE_ITEM_SLOTS && !remaining.isEmpty(); slot++) {
			if (!inventory.getItem(slot).isEmpty()) {
				continue;
			}
			inventory.setItem(slot, remaining.split(Math.min(remaining.getCount(), remaining.getMaxStackSize())));
		}
	}
}
