package name.modid;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class PowderExtractorMenu extends AbstractContainerMenu {
	private final PowderExtractorBlockEntity extractor;
	private final ContainerData data;

	public PowderExtractorMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, null, new SimpleContainerData(2));
	}

	public PowderExtractorMenu(int containerId, Inventory inventory, PowderExtractorBlockEntity extractor, ContainerData data) {
		super(Overcharged.POWDER_EXTRACTOR_MENU, containerId);
		this.extractor = extractor;
		this.data = data;
		checkContainerDataCount(data, 2);
		addSlot(new Slot(extractor == null ? new net.minecraft.world.SimpleContainer(2) : new ExtractorContainer(extractor), 0, 38, 47) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return PowderExtractorMenu.this.extractor != null && PowderExtractorMenu.this.extractor.canAcceptPotion(stack);
			}
		});
		addSlot(new Slot(extractor == null ? new net.minecraft.world.SimpleContainer(2) : new ExtractorContainer(extractor), 1, 123, 47) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}
		});
		addDataSlots(data);

		for (int row = 0; row < 2; row++) {
			for (int column = 0; column < 9; column++) {
				addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 84 + row * 18));
			}
		}
		for (int column = 0; column < 9; column++) {
			addSlot(new Slot(inventory, column, 8 + column * 18, 124));
		}
	}

	public int fluidUnits() {
		return data.get(0);
	}

	public int processingTicks() {
		return data.get(1);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		if (index < 2) {
			if (!moveItemStackTo(stack, 2, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (!moveItemStackTo(stack, 0, 1, false)) {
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
		return extractor == null || extractor.stillValid(player);
	}

	private static final class ExtractorContainer implements net.minecraft.world.Container {
		private final PowderExtractorBlockEntity extractor;

		private ExtractorContainer(PowderExtractorBlockEntity extractor) {
			this.extractor = extractor;
		}

		@Override public int getContainerSize() { return 2; }
		@Override public boolean isEmpty() { return extractor.getItem(0).isEmpty() && extractor.getItem(1).isEmpty(); }
		@Override public ItemStack getItem(int slot) { return extractor.getItem(slot); }
		@Override public ItemStack removeItem(int slot, int amount) { return extractor.removeItem(slot, amount); }
		@Override public ItemStack removeItemNoUpdate(int slot) { return extractor.removeItem(slot, getItem(slot).getCount()); }
		@Override public void setItem(int slot, ItemStack stack) { extractor.setItem(slot, stack); }
		@Override public void setChanged() { extractor.setChanged(); }
		@Override public boolean stillValid(Player player) { return extractor.stillValid(player); }
		@Override public void clearContent() { extractor.setItem(0, ItemStack.EMPTY); extractor.setItem(1, ItemStack.EMPTY); }
	}
}
