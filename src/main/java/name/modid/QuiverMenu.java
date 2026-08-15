package name.modid;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;

public class QuiverMenu extends AbstractContainerMenu {
	private static final int QUIVER_SLOT_COUNT = QuiverInventory.SLOT_COUNT;
	private final Container quiver;

	public QuiverMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(QUIVER_SLOT_COUNT));
	}

	public QuiverMenu(int containerId, Inventory inventory, Container quiver) {
		super(Overcharged.QUIVER_MENU, containerId);
		this.quiver = quiver;
		for (int row = 0; row < 2; row++) {
			for (int column = 0; column < 9; column++) {
				addSlot(new Slot(quiver, column + row * 9, 8 + column * 18, 13 + row * 18) {
					@Override
					public boolean mayPlace(ItemStack stack) {
						return stack.getItem() instanceof ArrowItem;
					}
				});
			}
		}
		addPlayerInventory(inventory);
	}

	public static void open(ServerPlayer player, InteractionHand hand, ItemStack quiver) {
		player.openMenu(new SimpleMenuProvider(
			(containerId, inventory, ignored) -> new QuiverMenu(containerId, inventory, new QuiverInventory(quiver)),
			Component.translatable("item.overcharged.quiver")
		));
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		if (index < QUIVER_SLOT_COUNT) {
			if (!moveItemStackTo(stack, QUIVER_SLOT_COUNT, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (stack.getItem() instanceof ArrowItem) {
			if (!moveItemStackTo(stack, 0, QUIVER_SLOT_COUNT, false)) {
				return ItemStack.EMPTY;
			}
		} else {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return quiver.stillValid(player);
	}

	private void addPlayerInventory(Inventory inventory) {
		for (int row = 0; row < 2; row++) {
			for (int column = 0; column < 9; column++) {
				addSlot(protectedPlayerSlot(inventory, 9 + row * 9 + column, 8 + column * 18, 53 + row * 18));
			}
		}
		for (int column = 0; column < 9; column++) {
			addSlot(protectedPlayerSlot(inventory, column, 8 + column * 18, 93));
		}
	}

	private static Slot protectedPlayerSlot(Inventory inventory, int slotIndex, int x, int y) {
		return new Slot(inventory, slotIndex, x, y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return !stack.is(Overcharged.QUIVER);
			}

			@Override
			public boolean mayPickup(Player player) {
				return !getItem().is(Overcharged.QUIVER);
			}
		};
	}
}
