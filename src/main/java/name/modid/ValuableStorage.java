package name.modid;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class ValuableStorage {
	public static final String TRADE_CREDIT_TAG = "OverchargedValuableTradeCredit";

	private ValuableStorage() {
	}

	public static int slotFor(ItemStack stack) {
		return slotFor(stack.getItem());
	}

	public static int slotFor(Item item) {
		if (item == Items.EMERALD) {
			return 0;
		}
		if (item == Overcharged.BRONZE_IDOL) {
			return 1;
		}
		if (item == Overcharged.SILVER_NECKLACE) {
			return 2;
		}
		return item == Overcharged.GOLD_CHALICE ? 3 : -1;
	}

	public static Item itemFor(int slot) {
		return switch (slot) {
			case 0 -> Items.EMERALD;
			case 1 -> Overcharged.BRONZE_IDOL;
			case 2 -> Overcharged.SILVER_NECKLACE;
			case 3 -> Overcharged.GOLD_CHALICE;
			default -> throw new IndexOutOfBoundsException("Invalid valuable slot: " + slot);
		};
	}

	public static boolean collect(ServerPlayer player, ItemStack stack) {
		int slot = slotFor(stack);
		if (slot < 0 || stack.isEmpty() || player.isCreative()) {
			return false;
		}
		((PlayerValuables) player).overcharged$addValuable(slot, stack.getCount());
		return true;
	}

	public static ItemStack createTradeCredit(ItemStack required) {
		ItemStack credit = required.copy();
		CustomData.update(DataComponents.CUSTOM_DATA, credit, tag -> tag.putBoolean(TRADE_CREDIT_TAG, true));
		return credit;
	}

	public static boolean isTradeCredit(ItemStack stack) {
		return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(TRADE_CREDIT_TAG);
	}

	public static void handleInteraction(ServerPlayer player, int slot, boolean withdraw, int amount) {
		if (slot < 0 || slot >= PlayerValuables.SLOT_COUNT || amount <= 0 || player.isCreative()
			|| player.containerMenu != player.inventoryMenu) {
			return;
		}
		PlayerValuables valuables = (PlayerValuables) player;
		Item item = itemFor(slot);
		ItemStack carried = player.containerMenu.getCarried();
		if (withdraw) {
			if (!carried.isEmpty() && !carried.is(item)) {
				return;
			}
			int freeSpace = carried.isEmpty() ? item.getDefaultInstance().getMaxStackSize() : carried.getMaxStackSize() - carried.getCount();
			int moved = Math.min(Math.min(amount, freeSpace), valuables.overcharged$getValuableCount(slot));
			if (moved <= 0 || !valuables.overcharged$removeValuable(slot, moved)) {
				return;
			}
			if (carried.isEmpty()) {
				player.containerMenu.setCarried(new ItemStack(item, moved));
			} else {
				carried.grow(moved);
				player.containerMenu.setCarried(carried);
			}
		} else if (carried.is(item)) {
			int moved = Math.min(amount, carried.getCount());
			valuables.overcharged$addValuable(slot, moved);
			carried.shrink(moved);
			player.containerMenu.setCarried(carried);
		} else {
			return;
		}
		player.inventoryMenu.broadcastChanges();
		player.containerMenu.broadcastChanges();
	}
}
