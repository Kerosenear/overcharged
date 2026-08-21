package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public final class VanillaPortalTeleports {
	private static final String DATA_NAME = "overcharged_vanilla_portal_teleports";
	private static final String PORTALS_TAG = "Portals";
	private static final int MAX_ACTIVE_PORTALS = 2;
	private static final int MAX_PORTAL_BLOCKS = 512;
	private static final ThreadLocal<Boolean> MUTATING = ThreadLocal.withInitial(() -> false);
	private static final ThreadLocal<Boolean> TNT_EXPLOSION = ThreadLocal.withInitial(() -> false);
	private static final SavedData.Factory<PortalData> FACTORY = new SavedData.Factory<>(
		PortalData::new,
		PortalData::load,
		DataFixTypes.LEVEL
	);

	private VanillaPortalTeleports() {
	}

	public static void beginTntExplosion() {
		TNT_EXPLOSION.set(true);
	}

	public static void endTntExplosion() {
		TNT_EXPLOSION.remove();
	}

	public static void onBlockChanged(ServerLevel level, BlockPos position, BlockState oldState, BlockState newState) {
		if (MUTATING.get() || (!oldState.is(Blocks.NETHER_PORTAL) && !newState.is(Blocks.NETHER_PORTAL))) {
			return;
		}

		PortalData data = get(level);
		if (oldState.is(Blocks.NETHER_PORTAL) && !newState.is(Blocks.NETHER_PORTAL)) {
			if (TNT_EXPLOSION.get() && data.belongsToActivePortal(level, position)) {
				data.deactivatePair(level);
			} else {
				data.prune(level);
			}
			return;
		}
		data.prune(level);
		if (!newState.is(Blocks.NETHER_PORTAL)) {
			return;
		}

		Set<Long> component = findPortalComponent(level, position);
		if (component.isEmpty()) {
			return;
		}
		data.removeComponentsTouching(component);
		if (data.portalAnchors.size() >= MAX_ACTIVE_PORTALS) {
			removePortalBlocks(level, component);
			return;
		}
		data.add(findAnchor(component));
	}

	public static DimensionTransition getDestination(ServerLevel level, Entity entity, BlockPos position) {
		PortalData data = get(level);
		data.prune(level);
		if (data.portalAnchors.size() != MAX_ACTIVE_PORTALS) {
			showMissingPairMessage(level, entity, position, data);
			return null;
		}

		Set<Long> sourceComponent = findPortalComponent(level, position);
		if (sourceComponent.isEmpty()) {
			return null;
		}
		long sourceAnchor = findAnchor(sourceComponent);
		if (!data.portalAnchors.contains(sourceAnchor)) {
			return null;
		}

		long destinationAnchor = data.portalAnchors.stream()
			.filter(anchor -> anchor != sourceAnchor)
			.findFirst()
			.orElse(sourceAnchor);
		if (destinationAnchor == sourceAnchor) {
			return null;
		}
		BlockPos destination = BlockPos.of(destinationAnchor);
		if (!level.getBlockState(destination).is(Blocks.NETHER_PORTAL)) {
			return null;
		}

		return new DimensionTransition(
			level,
			findExitPosition(level, destination),
			Vec3.ZERO,
			entity.getYRot(),
			entity.getXRot(),
			DimensionTransition.PLAY_PORTAL_SOUND
		);
	}

	private static void showMissingPairMessage(ServerLevel level, Entity entity, BlockPos position, PortalData data) {
		if (data.portalAnchors.size() != 1 || !(entity instanceof ServerPlayer player)) {
			return;
		}
		Set<Long> component = findPortalComponent(level, position);
		if (!component.isEmpty() && data.portalAnchors.contains(findAnchor(component))) {
			player.displayClientMessage(Component.translatable("message.overcharged.teleport_needs_pair"), true);
		}
	}

	private static Vec3 findExitPosition(ServerLevel level, BlockPos portalPosition) {
		Direction.Axis axis = level.getBlockState(portalPosition).getValue(NetherPortalBlock.AXIS);
		Direction normal = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
		for (Direction direction : new Direction[]{normal, normal.getOpposite()}) {
			BlockPos candidate = portalPosition.relative(direction);
			if (level.isEmptyBlock(candidate) && level.isEmptyBlock(candidate.above())
				&& level.getBlockState(candidate.below()).isFaceSturdy(level, candidate.below(), Direction.UP)) {
				return Vec3.atBottomCenterOf(candidate);
			}
		}
		return Vec3.atBottomCenterOf(portalPosition);
	}

	private static void removePortalBlocks(ServerLevel level, Set<Long> positions) {
		MUTATING.set(true);
		try {
			for (long packedPosition : positions) {
				BlockPos position = BlockPos.of(packedPosition);
				if (level.getBlockState(position).is(Blocks.NETHER_PORTAL)) {
					level.removeBlock(position, false);
				}
			}
		} finally {
			MUTATING.set(false);
		}
	}

	private static Set<Long> findPortalComponent(ServerLevel level, BlockPos start) {
		if (!level.getBlockState(start).is(Blocks.NETHER_PORTAL)) {
			return Set.of();
		}

		Set<Long> positions = new HashSet<>();
		ArrayDeque<BlockPos> pending = new ArrayDeque<>();
		positions.add(start.asLong());
		pending.add(start.immutable());
		while (!pending.isEmpty() && positions.size() < MAX_PORTAL_BLOCKS) {
			BlockPos current = pending.removeFirst();
			for (Direction direction : Direction.values()) {
				BlockPos adjacent = current.relative(direction);
				long packedAdjacent = adjacent.asLong();
				if (!positions.contains(packedAdjacent) && level.getBlockState(adjacent).is(Blocks.NETHER_PORTAL)) {
					positions.add(packedAdjacent);
					pending.add(adjacent);
				}
			}
		}
		return positions;
	}

	private static long findAnchor(Set<Long> positions) {
		long anchor = positions.iterator().next();
		for (long packedPosition : positions) {
			BlockPos candidate = BlockPos.of(packedPosition);
			BlockPos currentAnchor = BlockPos.of(anchor);
			if (candidate.getX() < currentAnchor.getX()
				|| candidate.getX() == currentAnchor.getX() && candidate.getY() < currentAnchor.getY()
				|| candidate.getX() == currentAnchor.getX() && candidate.getY() == currentAnchor.getY() && candidate.getZ() < currentAnchor.getZ()) {
				anchor = packedPosition;
			}
		}
		return anchor;
	}

	private static PortalData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}

	private static final class PortalData extends SavedData {
		private final Set<Long> portalAnchors = new HashSet<>();

		private void add(long anchor) {
			if (portalAnchors.add(anchor)) {
				setDirty();
			}
		}

		private void removeComponentsTouching(Set<Long> component) {
			if (portalAnchors.removeIf(component::contains)) {
				setDirty();
			}
		}

		private void prune(ServerLevel level) {
			if (portalAnchors.removeIf(anchor -> !level.getBlockState(BlockPos.of(anchor)).is(Blocks.NETHER_PORTAL))) {
				setDirty();
			}
		}

		private boolean belongsToActivePortal(ServerLevel level, BlockPos removedPosition) {
			for (long packedAnchor : portalAnchors) {
				BlockPos anchor = BlockPos.of(packedAnchor);
				if (anchor.equals(removedPosition)) {
					return true;
				}
				for (Direction direction : Direction.values()) {
					BlockPos neighbor = removedPosition.relative(direction);
					if (level.getBlockState(neighbor).is(Blocks.NETHER_PORTAL)
						&& findPortalComponent(level, neighbor).contains(packedAnchor)) {
						return true;
					}
				}
			}
			return false;
		}

		private void deactivatePair(ServerLevel level) {
			MUTATING.set(true);
			try {
				for (long packedAnchor : new HashSet<>(portalAnchors)) {
					for (long packedPosition : findPortalComponent(level, BlockPos.of(packedAnchor))) {
						BlockPos position = BlockPos.of(packedPosition);
						if (level.getBlockState(position).is(Blocks.NETHER_PORTAL)) {
							level.removeBlock(position, false);
						}
					}
				}
				portalAnchors.clear();
				setDirty();
			} finally {
				MUTATING.set(false);
			}
		}

		@Override
		public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
			long[] savedAnchors = new long[portalAnchors.size()];
			int index = 0;
			for (long anchor : portalAnchors) {
				savedAnchors[index++] = anchor;
			}
			tag.putLongArray(PORTALS_TAG, savedAnchors);
			return tag;
		}

		private static PortalData load(CompoundTag tag, HolderLookup.Provider registries) {
			PortalData data = new PortalData();
			for (long anchor : tag.getLongArray(PORTALS_TAG)) {
				data.portalAnchors.add(anchor);
			}
			return data;
		}
	}
}
