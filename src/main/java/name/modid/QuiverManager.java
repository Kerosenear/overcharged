package name.modid;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class QuiverManager {
	private static final String SELECTED_ARROW_TAG = "OverchargedSelectedArrow";
	private static final ThreadLocal<PendingQuiverAmmo> PENDING_AMMO = new ThreadLocal<>();

	private QuiverManager() {
	}

	public static ItemStack findProjectile(Player player, ItemStack weapon) {
		PENDING_AMMO.remove();
		Item selectedArrow = getSelectedArrow(weapon);
		ArrowCandidate candidate = findArrow(player, selectedArrow);
		if (candidate == null && selectedArrow != null) {
			candidate = findArrow(player, null);
		}
		if (candidate == null) {
			return ItemStack.EMPTY;
		}
		if (candidate.stack().getItem() != selectedArrow && !player.level().isClientSide) {
			setSelectedArrow(weapon, candidate.stack().getItem());
		}
		if (candidate.quiver() != null) {
			ItemStack projectile = candidate.stack().copy();
			PENDING_AMMO.set(new PendingQuiverAmmo(candidate.quiver(), projectile));
			return projectile;
		}
		return candidate.stack();
	}

	public static void consumePendingAmmo(ItemStack projectile, int consumed) {
		PendingQuiverAmmo pending = PENDING_AMMO.get();
		PENDING_AMMO.remove();
		if (pending == null || consumed <= 0 || !ItemStack.isSameItemSameComponents(projectile, pending.projectile())) {
			return;
		}
		NonNullList<ItemStack> contents = readContents(pending.quiver());
		for (ItemStack stored : contents) {
			if (!ItemStack.isSameItemSameComponents(stored, pending.projectile())) {
				continue;
			}
			stored.shrink(consumed);
			writeContents(pending.quiver(), contents);
			return;
		}
	}

	public static List<ItemStack> availableArrowTypes(Player player) {
		Map<Item, ItemStack> types = new LinkedHashMap<>();
		for (ArrowCandidate candidate : findAllArrows(player)) {
			types.putIfAbsent(candidate.stack().getItem(), candidate.stack().copyWithCount(1));
		}
		return new ArrayList<>(types.values());
	}

	public static boolean hasQuiver(Player player) {
		for (int slot = 0; slot < PlayerInventoryRows.ACTIVE_ITEM_SLOTS; slot++) {
			if (player.getInventory().getItem(slot).is(Overcharged.QUIVER)) {
				return true;
			}
		}
		return player.getOffhandItem().is(Overcharged.QUIVER);
	}

	public static Item getSelectedArrow(ItemStack weapon) {
		CustomData data = weapon.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
		if (!data.contains(SELECTED_ARROW_TAG)) {
			return null;
		}
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(
			ResourceLocation.parse(data.copyTag().getString(SELECTED_ARROW_TAG))
		).orElse(null);
	}

	public static void setSelectedArrow(ItemStack weapon, Item arrow) {
		CustomData.update(DataComponents.CUSTOM_DATA, weapon, tag ->
			tag.putString(SELECTED_ARROW_TAG, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(arrow).toString())
		);
	}

	private static ArrowCandidate findArrow(Player player, Item selectedArrow) {
		for (ArrowCandidate candidate : findAllArrows(player)) {
			if (selectedArrow == null || candidate.stack().is(selectedArrow)) {
				return candidate;
			}
		}
		return null;
	}

	private static List<ArrowCandidate> findAllArrows(Player player) {
		List<ArrowCandidate> candidates = new ArrayList<>();
		for (int slot = 0; slot < PlayerInventoryRows.ACTIVE_ITEM_SLOTS; slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.getItem() == Overcharged.QUIVER) {
				for (ItemStack stored : readContents(stack)) {
					if (isArrow(stored)) {
						candidates.add(new ArrowCandidate(stored, stack));
					}
				}
			} else if (isArrow(stack)) {
				candidates.add(new ArrowCandidate(stack, null));
			}
		}
		ItemStack offhand = player.getOffhandItem();
		if (offhand.getItem() == Overcharged.QUIVER) {
			for (ItemStack stored : readContents(offhand)) {
				if (isArrow(stored)) {
					candidates.add(new ArrowCandidate(stored, offhand));
				}
			}
		} else if (isArrow(offhand)) {
			candidates.add(new ArrowCandidate(offhand, null));
		}
		return candidates;
	}

	private static boolean isArrow(ItemStack stack) {
		return !stack.isEmpty() && stack.getItem() instanceof ArrowItem;
	}

	private static NonNullList<ItemStack> readContents(ItemStack quiver) {
		NonNullList<ItemStack> contents = NonNullList.withSize(QuiverInventory.SLOT_COUNT, ItemStack.EMPTY);
		quiver.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(contents);
		return contents;
	}

	private static void writeContents(ItemStack quiver, NonNullList<ItemStack> contents) {
		quiver.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
	}

	private record ArrowCandidate(ItemStack stack, ItemStack quiver) {
	}

	private record PendingQuiverAmmo(ItemStack quiver, ItemStack projectile) {
	}
}
