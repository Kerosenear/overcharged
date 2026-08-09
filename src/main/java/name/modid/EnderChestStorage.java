package name.modid;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.SimpleMenuProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class EnderChestStorage {
	private static final String DATA_NAME = "overcharged_ender_chest";
	private static final String DIMENSION_TAG = "Dimension";
	private static final String POSITION_TAG = "Position";
	private static final String ITEMS_TAG = "Items";
	private static final long STASH_DAMAGE_COOLDOWN_TICKS = 100L;
	private static final Map<UUID, Long> STASH_COOLDOWNS = new HashMap<>();
	private static final SavedData.Factory<EnderChestData> FACTORY = new SavedData.Factory<>(
		EnderChestData::new,
		EnderChestData::load,
		DataFixTypes.LEVEL
	);

	private EnderChestStorage() {
	}

	public static boolean hasChest(MinecraftServer server) {
		EnderChestData data = getData(server);
		return data.hasChest() && data.isStillPlaced(server);
	}

	public static boolean canPlaceChest(ServerLevel level) {
		return !hasChest(level.getServer());
	}

	public static void onBlockChanged(ServerLevel level, BlockPos position, boolean wasEnderChest, boolean isEnderChest) {
		if (wasEnderChest == isEnderChest) {
			return;
		}

		EnderChestData data = getData(level.getServer());
		if (isEnderChest) {
			if (data.registerIfAbsent(level, position)) {
				syncAll(level.getServer());
			}
		} else if (data.isChestAt(level, position)) {
			Containers.dropContents(level, position, data.inventory());
			data.clear();
			syncAll(level.getServer());
		}
	}

	public static boolean open(ServerPlayer player, ServerLevel level, BlockPos position, EnderChestBlockEntity chest) {
		EnderChestData data = getData(level.getServer());
		if (!data.isChestAt(level, position)) {
			if (hasChest(level.getServer())) {
				player.displayClientMessage(Component.translatable("message.overcharged.single_ender_chest"), true);
				return false;
			}
			if (data.registerIfAbsent(level, position)) {
				syncAll(level.getServer());
			}
		}

		Container container = new EnderChestAccessContainer(data.inventory(), chest);
		player.openMenu(new SimpleMenuProvider(
			(menuId, inventory, ignored) -> new ChestMenu(MenuType.GENERIC_9x5, menuId, inventory, container, 5),
			Component.translatable("container.enderchest")
		));
		return true;
	}

	public static void depositCarriedItem(ServerPlayer player) {
		EnderChestData data = getData(player.server);
		if (!hasChest(player.server) || isStashOnCooldown(player)) {
			return;
		}

		SimpleContainer chestInventory = data.inventory();
		ItemStack carried = player.containerMenu.getCarried();
		if (carried.isEmpty()) {
			return;
		}

		ItemStack remaining = carried.copy();
		moveIntoMatchingStacks(chestInventory, remaining);
		if (!remaining.isEmpty()) {
			moveIntoEmptyStacks(chestInventory, remaining);
		}
		if (remaining.getCount() != carried.getCount()) {
			player.containerMenu.setCarried(remaining);
			chestInventory.setChanged();
			player.inventoryMenu.broadcastChanges();
			player.containerMenu.broadcastChanges();
		}
	}

	public static void applyStashDamageCooldown(ServerPlayer player) {
		STASH_COOLDOWNS.put(player.getUUID(), player.level().getGameTime() + STASH_DAMAGE_COOLDOWN_TICKS);
		ServerPlayNetworking.send(player, new EnderChestCooldownPayload((int) STASH_DAMAGE_COOLDOWN_TICKS));
	}

	private static boolean isStashOnCooldown(ServerPlayer player) {
		long now = player.level().getGameTime();
		Long readyAt = STASH_COOLDOWNS.get(player.getUUID());
		if (readyAt == null) {
			return false;
		}
		if (readyAt <= now) {
			STASH_COOLDOWNS.remove(player.getUUID());
			return false;
		}
		return true;
	}

	public static boolean storeItem(MinecraftServer server, ItemStack stack) {
		if (!hasChest(server)) {
			return false;
		}

		SimpleContainer chestInventory = getData(server).inventory();
		ItemStack remaining = stack.copy();
		moveIntoMatchingStacks(chestInventory, remaining);
		if (!remaining.isEmpty()) {
			moveIntoEmptyStacks(chestInventory, remaining);
		}
		if (!remaining.isEmpty()) {
			return false;
		}
		chestInventory.setChanged();
		return true;
	}

	private static boolean containsMatchingStack(SimpleContainer inventory, ItemStack stack) {
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (ItemStack.isSameItemSameComponents(inventory.getItem(slot), stack)) {
				return true;
			}
		}
		return false;
	}

	private static void moveIntoMatchingStacks(SimpleContainer inventory, ItemStack remaining) {
		for (int slot = 0; slot < inventory.getContainerSize() && !remaining.isEmpty(); slot++) {
			ItemStack chestStack = inventory.getItem(slot);
			if (!ItemStack.isSameItemSameComponents(chestStack, remaining)) {
				continue;
			}
			int moved = Math.min(remaining.getCount(), chestStack.getMaxStackSize() - chestStack.getCount());
			if (moved > 0) {
				chestStack.grow(moved);
				remaining.shrink(moved);
			}
		}
	}

	private static void moveIntoEmptyStacks(SimpleContainer inventory, ItemStack remaining) {
		for (int slot = 0; slot < inventory.getContainerSize() && !remaining.isEmpty(); slot++) {
			if (!inventory.getItem(slot).isEmpty()) {
				continue;
			}
			int moved = Math.min(remaining.getCount(), remaining.getMaxStackSize());
			inventory.setItem(slot, remaining.split(moved));
		}
	}

	public static void sync(ServerPlayer player) {
		ServerPlayNetworking.send(player, new EnderChestAvailabilityPayload(hasChest(player.server)));
	}

	private static void syncAll(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			sync(player);
		}
	}

	private static EnderChestData getData(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}

	private static final class EnderChestAccessContainer implements Container {
		private final SimpleContainer inventory;
		private final EnderChestBlockEntity chest;

		private EnderChestAccessContainer(SimpleContainer inventory, EnderChestBlockEntity chest) {
			this.inventory = inventory;
			this.chest = chest;
		}

		@Override
		public int getContainerSize() {
			return inventory.getContainerSize();
		}

		@Override
		public boolean isEmpty() {
			return inventory.isEmpty();
		}

		@Override
		public ItemStack getItem(int slot) {
			return inventory.getItem(slot);
		}

		@Override
		public ItemStack removeItem(int slot, int amount) {
			return inventory.removeItem(slot, amount);
		}

		@Override
		public ItemStack removeItemNoUpdate(int slot) {
			return inventory.removeItemNoUpdate(slot);
		}

		@Override
		public void setItem(int slot, ItemStack stack) {
			inventory.setItem(slot, stack);
		}

		@Override
		public void setChanged() {
			inventory.setChanged();
		}

		@Override
		public boolean stillValid(Player player) {
			return chest.stillValid(player);
		}

		@Override
		public void startOpen(Player player) {
			chest.startOpen(player);
		}

		@Override
		public void stopOpen(Player player) {
			chest.stopOpen(player);
		}

		@Override
		public void clearContent() {
			inventory.clearContent();
		}
	}

	private static final class EnderChestData extends SavedData {
		private ResourceKey<Level> dimension;
		private BlockPos position;
		private final SimpleContainer inventory = new SimpleContainer(45) {
			@Override
			public void setChanged() {
				super.setChanged();
				EnderChestData.this.setDirty();
			}
		};

		private boolean hasChest() {
			return dimension != null && position != null;
		}

		private boolean isChestAt(ServerLevel level, BlockPos position) {
			return hasChest() && dimension.equals(level.dimension()) && this.position.equals(position);
		}

		private boolean isStillPlaced(MinecraftServer server) {
			if (!hasChest()) {
				return false;
			}
			ServerLevel level = server.getLevel(dimension);
			if (level != null && level.getBlockState(position).is(Blocks.ENDER_CHEST)) {
				return true;
			}
			clear();
			return false;
		}

		private boolean registerIfAbsent(ServerLevel level, BlockPos position) {
			if (hasChest()) {
				return false;
			}
			dimension = level.dimension();
			this.position = position.immutable();
			setDirty();
			return true;
		}

		private SimpleContainer inventory() {
			return inventory;
		}

		private void clear() {
			dimension = null;
			position = null;
			inventory.clearContent();
			setDirty();
		}

		@Override
		public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
			if (hasChest()) {
				tag.putString(DIMENSION_TAG, dimension.location().toString());
				tag.putLong(POSITION_TAG, position.asLong());
			}
			tag.put(ITEMS_TAG, inventory.createTag(registries));
			return tag;
		}

		private static EnderChestData load(CompoundTag tag, HolderLookup.Provider registries) {
			EnderChestData data = new EnderChestData();
			if (tag.contains(DIMENSION_TAG, Tag.TAG_STRING) && tag.contains(POSITION_TAG, Tag.TAG_LONG)) {
				ResourceLocation dimensionId = ResourceLocation.parse(tag.getString(DIMENSION_TAG));
				data.dimension = ResourceKey.create(Registries.DIMENSION, dimensionId);
				data.position = BlockPos.of(tag.getLong(POSITION_TAG));
			}
			data.inventory.fromTag(tag.getList(ITEMS_TAG, Tag.TAG_COMPOUND), registries);
			return data;
		}
	}
}
