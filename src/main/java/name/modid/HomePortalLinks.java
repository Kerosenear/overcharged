package name.modid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

public final class HomePortalLinks {
	private static final String DATA_NAME = "overcharged_home_portals";
	private static final String VOLCANO_PORTALS_TAG = "VolcanoPortals";
	private static final String LINKS_TAG = "Links";
	private static final String HOME_TAG = "Home";
	private static final String VOLCANO_TAG = "Volcano";
	private static final int PORTAL_SIZE = 4;
	private static final SavedData.Factory<HomePortalData> FACTORY = new SavedData.Factory<>(
		HomePortalData::new,
		HomePortalData::load,
		DataFixTypes.LEVEL
	);
	private static boolean mutatingPortalBlocks;

	private HomePortalLinks() {
	}

	public static boolean tryActivate(ItemEntity itemEntity) {
		if (!(itemEntity.level() instanceof ServerLevel nether)
			|| nether.dimension() != Level.NETHER
			|| !itemEntity.getItem().is(Overcharged.OVERVORLD_CHORUS_FRUIT)) {
			return false;
		}

		BlockPos itemPosition = itemEntity.blockPosition();
		for (int baseX = itemPosition.getX() - 2; baseX <= itemPosition.getX() - 1; baseX++) {
			for (int baseZ = itemPosition.getZ() - 2; baseZ <= itemPosition.getZ() - 1; baseZ++) {
				BlockPos base = new BlockPos(baseX, itemPosition.getY(), baseZ);
				if (!isInactiveFrame(nether, base)) {
					continue;
				}

				BlockPos homeAnchor = base.offset(1, 0, 1);
				BlockPos volcanoAnchor = getData(nether.getServer()).findNearestVolcano(homeAnchor);
				if (volcanoAnchor == null) {
					return false;
				}

				placePortal(nether, homeAnchor);
				getData(nether.getServer()).link(homeAnchor, volcanoAnchor);
				ItemStack stack = itemEntity.getItem();
				stack.shrink(1);
				if (stack.isEmpty()) {
					itemEntity.discard();
				}
				return true;
			}
		}
		return false;
	}

	public static void registerVolcanoPortal(ServerLevel level, BlockPos position) {
		if (level.dimension() == Level.OVERWORLD) {
			getData(level.getServer()).registerVolcano(position);
		}
	}

	public static BlockPos getHomeDestination(ServerLevel overworld, BlockPos volcanoPosition) {
		if (overworld.dimension() != Level.OVERWORLD) {
			return null;
		}

		HomePortalData data = getData(overworld.getServer());
		for (Map.Entry<Long, Long> link : data.links().entrySet()) {
			BlockPos volcanoAnchor = BlockPos.of(link.getValue());
			if (isSameVolcanoPortal(overworld, volcanoPosition, volcanoAnchor)) {
				BlockPos homeAnchor = BlockPos.of(link.getKey());
				ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
				if (nether != null && isActiveFrame(nether, homeAnchor.offset(-1, 0, -1))) {
					return homeAnchor;
				}
				data.unlink(homeAnchor, nether);
				return null;
			}
		}
		return null;
	}

	public static BlockPos getVolcanoDestination(ServerLevel nether, BlockPos homePosition) {
		if (nether.dimension() != Level.NETHER) {
			return null;
		}

		HomePortalData data = getData(nether.getServer());
		for (Map.Entry<Long, Long> link : data.links().entrySet()) {
			BlockPos homeAnchor = BlockPos.of(link.getKey());
			if (isHomePortalPosition(homePosition, homeAnchor)) {
				return BlockPos.of(link.getValue());
			}
		}
		return null;
	}

	public static void onBlockChanged(ServerLevel level, BlockPos changedPosition) {
		if (mutatingPortalBlocks || level.dimension() != Level.NETHER) {
			return;
		}

		HomePortalData data = getData(level.getServer());
		for (long packedHome : new ArrayList<>(data.links().keySet())) {
			BlockPos homeAnchor = BlockPos.of(packedHome);
			BlockPos base = homeAnchor.offset(-1, 0, -1);
			if (isWithinFrame(changedPosition, base) && !isActiveFrame(level, base)) {
				data.unlink(homeAnchor, level);
			}
		}
	}

	private static HomePortalData getData(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}

	private static boolean isInactiveFrame(ServerLevel level, BlockPos base) {
		return hasFrame(level, base, Blocks.AIR);
	}

	private static boolean isActiveFrame(ServerLevel level, BlockPos base) {
		return hasFrame(level, base, Overcharged.HOME_PORTAL);
	}

	private static boolean hasFrame(ServerLevel level, BlockPos base, net.minecraft.world.level.block.Block centerBlock) {
		for (int offsetX = 0; offsetX < PORTAL_SIZE; offsetX++) {
			for (int offsetZ = 0; offsetZ < PORTAL_SIZE; offsetZ++) {
				BlockState state = level.getBlockState(base.offset(offsetX, 0, offsetZ));
				boolean corner = (offsetX == 0 || offsetX == 3) && (offsetZ == 0 || offsetZ == 3);
				boolean center = offsetX >= 1 && offsetX <= 2 && offsetZ >= 1 && offsetZ <= 2;
				if (corner && !state.is(Overcharged.PURE_GOLD_BLOCK)
					|| !corner && !center && !state.is(Blocks.NETHER_BRICKS)
					|| center && !state.is(centerBlock)) {
					return false;
				}
			}
		}
		return true;
	}

	private static void placePortal(ServerLevel level, BlockPos anchor) {
		mutatingPortalBlocks = true;
		try {
			for (int offsetX = 0; offsetX < 2; offsetX++) {
				for (int offsetZ = 0; offsetZ < 2; offsetZ++) {
					level.setBlock(anchor.offset(offsetX, 0, offsetZ), Overcharged.HOME_PORTAL.defaultBlockState(), 3);
				}
			}
		} finally {
			mutatingPortalBlocks = false;
		}
	}

	private static boolean isHomePortalPosition(BlockPos position, BlockPos anchor) {
		return position.getY() == anchor.getY()
			&& position.getX() >= anchor.getX() && position.getX() <= anchor.getX() + 1
			&& position.getZ() >= anchor.getZ() && position.getZ() <= anchor.getZ() + 1;
	}

	private static boolean isWithinFrame(BlockPos position, BlockPos base) {
		return position.getY() == base.getY()
			&& position.getX() >= base.getX() && position.getX() < base.getX() + PORTAL_SIZE
			&& position.getZ() >= base.getZ() && position.getZ() < base.getZ() + PORTAL_SIZE;
	}

	private static boolean isSameVolcanoPortal(ServerLevel level, BlockPos start, BlockPos expected) {
		if (!level.getBlockState(start).is(Overcharged.VOLCANO_NETHER_PORTAL)) {
			return false;
		}

		Set<Long> visited = new HashSet<>();
		List<BlockPos> pending = new ArrayList<>();
		pending.add(start);
		while (!pending.isEmpty() && visited.size() < 128) {
			BlockPos current = pending.removeLast();
			if (!visited.add(current.asLong())) {
				continue;
			}
			if (current.equals(expected)) {
				return true;
			}
			for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
				BlockPos adjacent = current.relative(direction);
				if (!visited.contains(adjacent.asLong()) && level.getBlockState(adjacent).is(Overcharged.VOLCANO_NETHER_PORTAL)) {
					pending.add(adjacent);
				}
			}
		}
		return false;
	}

	private static final class HomePortalData extends SavedData {
		private final Set<Long> volcanoPortals = new HashSet<>();
		private final Map<Long, Long> homeToVolcano = new HashMap<>();

		private void registerVolcano(BlockPos position) {
			if (volcanoPortals.add(position.asLong())) {
				setDirty();
			}
		}

		private BlockPos findNearestVolcano(BlockPos homePosition) {
			long nearest = Long.MIN_VALUE;
			double nearestDistance = Double.MAX_VALUE;
			double targetX = homePosition.getX() * 8.0D;
			double targetZ = homePosition.getZ() * 8.0D;
			for (long packedPortal : volcanoPortals) {
				BlockPos portal = BlockPos.of(packedPortal);
				double distanceX = portal.getX() - targetX;
				double distanceZ = portal.getZ() - targetZ;
				double distance = distanceX * distanceX + distanceZ * distanceZ;
				if (distance < nearestDistance) {
					nearestDistance = distance;
					nearest = packedPortal;
				}
			}
			return nearest == Long.MIN_VALUE ? null : BlockPos.of(nearest);
		}

		private void link(BlockPos home, BlockPos volcano) {
			Long existingHome = null;
			for (Map.Entry<Long, Long> entry : homeToVolcano.entrySet()) {
				if (entry.getValue() == volcano.asLong()) {
					existingHome = entry.getKey();
					break;
				}
			}
			if (existingHome != null) {
				homeToVolcano.remove(existingHome);
			}
			homeToVolcano.put(home.asLong(), volcano.asLong());
			setDirty();
		}

		private Map<Long, Long> links() {
			return homeToVolcano;
		}

		private void unlink(BlockPos home, ServerLevel nether) {
			if (homeToVolcano.remove(home.asLong()) == null) {
				return;
			}
			setDirty();
			if (nether == null) {
				return;
			}
			mutatingPortalBlocks = true;
			try {
				for (int offsetX = 0; offsetX < 2; offsetX++) {
					for (int offsetZ = 0; offsetZ < 2; offsetZ++) {
						BlockPos portal = home.offset(offsetX, 0, offsetZ);
						if (nether.getBlockState(portal).is(Overcharged.HOME_PORTAL)) {
							nether.removeBlock(portal, false);
						}
					}
				}
			} finally {
				mutatingPortalBlocks = false;
			}
		}

		@Override
		public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
			tag.putLongArray(VOLCANO_PORTALS_TAG, new ArrayList<>(volcanoPortals));
			ListTag links = new ListTag();
			for (Map.Entry<Long, Long> link : homeToVolcano.entrySet()) {
				CompoundTag entry = new CompoundTag();
				entry.putLong(HOME_TAG, link.getKey());
				entry.putLong(VOLCANO_TAG, link.getValue());
				links.add(entry);
			}
			tag.put(LINKS_TAG, links);
			return tag;
		}

		private static HomePortalData load(CompoundTag tag, HolderLookup.Provider registries) {
			HomePortalData data = new HomePortalData();
			for (long portal : tag.getLongArray(VOLCANO_PORTALS_TAG)) {
				data.volcanoPortals.add(portal);
			}
			for (Tag entryTag : tag.getList(LINKS_TAG, Tag.TAG_COMPOUND)) {
				CompoundTag entry = (CompoundTag) entryTag;
				data.homeToVolcano.put(entry.getLong(HOME_TAG), entry.getLong(VOLCANO_TAG));
			}
			return data;
		}
	}
}
