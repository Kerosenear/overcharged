package name.modid;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class WeaponArrowSelectorMenu extends AbstractContainerMenu {
	private static final int ARROW_SLOT_COUNT = 18;
	private final Container arrows;
	private final ItemStack weapon;

	public WeaponArrowSelectorMenu(int containerId, Inventory inventory) {
		this(containerId, inventory, new SimpleContainer(ARROW_SLOT_COUNT), ItemStack.EMPTY);
	}

	private WeaponArrowSelectorMenu(int containerId, Inventory inventory, Container arrows, ItemStack weapon) {
		super(Overcharged.WEAPON_ARROW_SELECTOR_MENU, containerId);
		this.arrows = arrows;
		this.weapon = weapon;
		for (int row = 0; row < 2; row++) {
			for (int column = 0; column < 9; column++) {
				addSlot(new Slot(arrows, column + row * 9, 8 + column * 18, 13 + row * 18) {
					@Override
					public boolean mayPlace(ItemStack stack) {
						return false;
					}

					@Override
					public boolean mayPickup(Player player) {
						return false;
					}
				});
			}
		}
		addPlayerInventory(inventory);
	}

	public static void open(ServerPlayer player, InteractionHand hand) {
		if (!QuiverManager.hasQuiver(player)) {
			return;
		}
		ItemStack weapon = player.getItemInHand(hand);
		SimpleContainer arrows = new SimpleContainer(ARROW_SLOT_COUNT);
		List<ItemStack> available = QuiverManager.availableArrowTypes(player);
		for (int index = 0; index < Math.min(available.size(), ARROW_SLOT_COUNT); index++) {
			arrows.setItem(index, available.get(index));
		}
		player.openMenu(new SimpleMenuProvider(
			(containerId, inventory, ignored) -> new WeaponArrowSelectorMenu(containerId, inventory, arrows, weapon),
			Component.literal("Select arrow")
		));
	}

	@Override
	public void clicked(int slotId, int button, ClickType clickType, Player player) {
		if (slotId >= 0 && slotId < ARROW_SLOT_COUNT && arrows.getItem(slotId).getItem() instanceof net.minecraft.world.item.ArrowItem) {
			QuiverManager.setSelectedArrow(weapon, arrows.getItem(slotId).getItem());
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.closeContainer();
			}
			return;
		}
		super.clicked(slotId, button, clickType, player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}

	private void addPlayerInventory(Inventory inventory) {
		for (int row = 0; row < 2; row++) {
			for (int column = 0; column < 9; column++) {
				addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 53 + row * 18));
			}
		}
		for (int column = 0; column < 9; column++) {
			addSlot(new Slot(inventory, column, 8 + column * 18, 93));
		}
	}
}
