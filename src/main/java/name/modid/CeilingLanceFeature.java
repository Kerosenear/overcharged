package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Places the long Nether ceiling stalactites as actual overlapping cones. */
public class CeilingLanceFeature extends Feature<NoneFeatureConfiguration> {
	private static final int MIN_TIP_Y = NetherVerticalLayout.MIN_LANCE_TIP;
	private static final int CEILING_ROOT_Y = NetherVerticalLayout.CEILING_ROOT;
	private static final int FLOOR_ROOT_Y = NetherVerticalLayout.UPPER_PLATFORM_ROOT;
	private static final int ROOT_EMBED_DEPTH = 6;
	private static final int MAX_JOIN_GAP = 5;

	public CeilingLanceFeature() {
		super(NoneFeatureConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
		WorldGenLevel level = context.level();
		RandomSource random = context.random();
		BlockPos origin = context.origin();
		BlockPos anchor = findCeilingAnchor(level, origin.getX(), origin.getZ());
		if (anchor == null) {
			return false;
		}
		float roll = random.nextFloat();
		if (roll < 0.58F) {
			placeSmallGroup(level, random, anchor, 1.0F);
		} else if (roll < 0.92F) {
			placeRegularCluster(level, random, anchor, 1.0F);
		} else {
			placeMegaCluster(level, random, anchor);
		}
		return true;
	}

	private static void placeSmallGroup(WorldGenLevel level, RandomSource random, BlockPos anchor, float scale) {
		int count = 1 + random.nextInt(3);
		for (int index = 0; index < count; index++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double distance = index == 0 ? 0.0 : 2.0 + random.nextDouble() * 7.0 * scale;
			placeAt(
				level,
				random,
				anchor,
				(int) Math.round(Math.cos(angle) * distance),
				(int) Math.round(Math.sin(angle) * distance),
				12 + random.nextInt(20),
				0.6 + random.nextDouble() * 1.4
			);
		}
	}

	private static void placeRegularCluster(WorldGenLevel level, RandomSource random, BlockPos anchor, float scale) {
		int count = 10 + random.nextInt(6);
		double clusterRadius = 10.0 * scale;
		for (int index = 0; index < count; index++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double distance = Math.sqrt(random.nextDouble()) * clusterRadius;
			double centerWeight = 1.0 - distance / clusterRadius;
			double hierarchy = Math.pow(centerWeight, 1.6);
			int length = Math.max(9, (int) Math.round((14.0 + hierarchy * 60.0 + random.nextInt(10)) * scale));
			double radius = (0.6 + Math.pow(centerWeight, 1.4) * 4.2 + random.nextDouble() * 0.6)
				* (0.75 + random.nextDouble() * 0.7) * scale;
			if (centerWeight > 0.58 && random.nextFloat() < 0.045F) {
				radius *= 1.55 + random.nextDouble() * 1.25;
				length = Math.max(length, (int) Math.round((58.0 + random.nextInt(12)) * scale));
			}
			radius = Math.min(11.5, radius);
			placeAt(
				level,
				random,
				anchor,
				(int) Math.round(Math.cos(angle) * distance),
				(int) Math.round(Math.sin(angle) * distance),
				length,
				radius
			);
		}
	}

	private static void placeMegaCluster(WorldGenLevel level, RandomSource random, BlockPos anchor) {
		int count = 30 + random.nextInt(11);
		double clusterRadius = 23.0;
		for (int index = 0; index < count; index++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double distance = Math.sqrt(random.nextDouble()) * clusterRadius;
			double centerWeight = 1.0 - distance / clusterRadius;
			double hierarchy = Math.pow(centerWeight, 1.7);
			int length = 13 + (int) Math.round(hierarchy * 67.0) + random.nextInt(11);
			double radius = (0.55 + Math.pow(centerWeight, 1.5) * 6.2 + random.nextDouble() * 0.7)
				* (0.75 + random.nextDouble() * 0.85);
			if (centerWeight > 0.42 && random.nextFloat() < 0.08F) {
				radius *= 1.65 + random.nextDouble() * 1.15;
				length = Math.max(length, 61 + random.nextInt(12));
			}
			radius = Math.min(14.0, radius);
			placeAt(
				level,
				random,
				anchor,
				(int) Math.round(Math.cos(angle) * distance),
				(int) Math.round(Math.sin(angle) * distance),
				length,
				radius
			);
		}

		int satelliteClusters = 1 + random.nextInt(3);
		for (int index = 0; index < satelliteClusters; index++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double distance = 27.0 + random.nextDouble() * 18.0;
			BlockPos satellite = anchor.offset(
				(int) Math.round(Math.cos(angle) * distance),
				0,
				(int) Math.round(Math.sin(angle) * distance)
			);
			placeRegularCluster(level, random, satellite, 0.72F);
		}

		int satelliteSingles = 2 + random.nextInt(4);
		for (int index = 0; index < satelliteSingles; index++) {
			double angle = random.nextDouble() * Math.PI * 2.0;
			double distance = 27.0 + random.nextDouble() * 28.0;
			BlockPos satellite = anchor.offset(
				(int) Math.round(Math.cos(angle) * distance),
				0,
				(int) Math.round(Math.sin(angle) * distance)
			);
			placeSmallGroup(level, random, satellite, 0.65F);
		}
	}

	private static void placeAt(
		WorldGenLevel level,
		RandomSource random,
		BlockPos groupAnchor,
		int xOffset,
		int zOffset,
		int requestedLength,
		double baseRadius
	) {
		BlockPos detectedAnchor = findCeilingAnchor(level, groupAnchor.getX() + xOffset, groupAnchor.getZ() + zOffset);
		if (detectedAnchor == null) {
			return;
		}
		// Every member begins at the same fixed ceiling stratum. This lets nearby
		// stalactites overlap naturally without treating another stalactite as roof.
		BlockPos anchor = new BlockPos(detectedAnchor.getX(), CEILING_ROOT_Y, detectedAnchor.getZ());

		int maximumLength = Math.max(0, anchor.getY() - MIN_TIP_Y);
		if (baseRadius >= 6.5) {
			// A true giant is long enough to turn into a column whenever it is over
			// the normal platform stratum rather than ending as a broad short cone.
			requestedLength = Math.max(requestedLength, anchor.getY() - FLOOR_ROOT_Y + 3);
		}
		int length = Math.min(requestedLength, maximumLength);
		if (length < 8) {
			return;
		}

		// Start several blocks inside the ceiling. The visible tip remains at the
		// requested height, while the root is properly buried in the shell.
		BlockPos rootAnchor = anchor.above(ROOT_EMBED_DEPTH);
		int totalLength = length + ROOT_EMBED_DEPTH;
		double leanAngle = random.nextDouble() * Math.PI * 2.0;
		double leanDistance = 0.7 + random.nextDouble() * Math.min(4.5, baseRadius * 1.35);
		double phase = random.nextDouble() * Math.PI * 2.0;
		BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();

		for (int depth = 0; depth < totalLength; depth++) {
			int y = rootAnchor.getY() - 1 - depth;
			double progress = (depth + 0.35) / totalLength;
			double taper = Math.pow(1.0 - progress, 0.72);
			double layerRadius = Math.max(0.28, baseRadius * taper);
			double centerX = rootAnchor.getX() + Math.cos(leanAngle) * leanDistance * progress
				+ Math.sin(phase + depth * 0.43) * 0.34 * (1.0 - progress);
			double centerZ = rootAnchor.getZ() + Math.sin(leanAngle) * leanDistance * progress
				+ Math.cos(phase + depth * 0.37) * 0.34 * (1.0 - progress);
			int radiusCeiling = (int) Math.ceil(layerRadius + 0.5);

			for (int localX = -radiusCeiling; localX <= radiusCeiling; localX++) {
				for (int localZ = -radiusCeiling; localZ <= radiusCeiling; localZ++) {
					double xDistance = rootAnchor.getX() + localX + 0.5 - centerX;
					double zDistance = rootAnchor.getZ() + localZ + 0.5 - centerZ;
					double edgeAngle = Math.atan2(zDistance, xDistance);
					double organicRadius = layerRadius * (
						1.0 + Math.sin(edgeAngle * 3.0 + phase + depth * 0.21) * 0.16
							+ Math.cos(edgeAngle * 5.0 - phase + depth * 0.17) * 0.09
					);
					if (xDistance * xDistance + zDistance * zDistance > organicRadius * organicRadius) {
						continue;
					}
					position.set(rootAnchor.getX() + localX, y, rootAnchor.getZ() + localZ);
					BlockState state = level.getBlockState(position);
					if (level.isEmptyBlock(position)) {
						level.setBlock(position, Blocks.NETHERRACK.defaultBlockState(), 3);
					}
				}
			}
		}
		placeCeilingRoot(level, anchor, baseRadius, phase);

		if (length >= 26 && baseRadius >= 1.55) {
			placeJoiningFloorSpire(level, random, rootAnchor, totalLength, baseRadius, leanAngle, leanDistance, phase);
		}
	}

	private static void placeJoiningFloorSpire(
		WorldGenLevel level,
		RandomSource random,
		BlockPos ceilingAnchor,
		int lanceLength,
		double lanceRadius,
		double leanAngle,
		double leanDistance,
		double phase
	) {
		double tipProgress = (lanceLength - 0.65) / lanceLength;
		int tipX = (int) Math.round(
			ceilingAnchor.getX() + Math.cos(leanAngle) * leanDistance * tipProgress
				+ Math.sin(phase + (lanceLength - 1) * 0.43) * 0.34 * (1.0 - tipProgress)
		);
		int tipZ = (int) Math.round(
			ceilingAnchor.getZ() + Math.sin(leanAngle) * leanDistance * tipProgress
				+ Math.cos(phase + (lanceLength - 1) * 0.37) * 0.34 * (1.0 - tipProgress)
		);
		int tipY = ceilingAnchor.getY() - lanceLength;
		BlockPos platform = findPlatformAnchor(level, tipX, tipZ);
		if (platform == null) {
			int supportSeparation = tipY - FLOOR_ROOT_Y;
			if (supportSeparation < -12 || supportSeparation > MAX_JOIN_GAP
				|| !isNarrowPlatformCrack(level, tipX, tipZ)) {
				return;
			}
			platform = new BlockPos(tipX, FLOOR_ROOT_Y, tipZ);
			placeSupportPlatform(level, random, platform, Math.min(7.0, Math.max(4.0, lanceRadius * 1.3)), phase);
		}

		int separation = tipY - platform.getY();
		if (separation < -12 || separation > MAX_JOIN_GAP) {
			return;
		}
		int height = Math.min(
			lanceLength - 6,
			Math.max(16, (int) Math.round(lanceLength * (0.55 + random.nextDouble() * 0.25)))
		);

		double baseAngle = random.nextDouble() * Math.PI * 2.0;
		double baseDrift = 0.4 + random.nextDouble() * Math.min(2.7, lanceRadius * 0.60);
		double baseX = platform.getX() + Math.cos(baseAngle) * baseDrift;
		double baseZ = platform.getZ() + Math.sin(baseAngle) * baseDrift;
		double platformRadius = Math.max(1.8, lanceRadius * (0.90 + random.nextDouble() * 0.30));
		int totalHeight = height + ROOT_EMBED_DEPTH;
		BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();

		for (int levelHeight = 0; levelHeight < totalHeight; levelHeight++) {
			double progress = (levelHeight + 0.35) / totalHeight;
			double taper = Math.pow(1.0 - progress, 0.76);
			double layerRadius = Math.max(0.28, platformRadius * taper);
			double centerX = baseX + (tipX - baseX) * progress
				+ Math.sin(phase + levelHeight * 0.51) * 0.48 * (1.0 - progress)
				+ Math.cos(phase * 1.7 + levelHeight * 0.19) * 0.18;
			double centerZ = baseZ + (tipZ - baseZ) * progress
				+ Math.cos(phase + levelHeight * 0.47) * 0.48 * (1.0 - progress)
				+ Math.sin(phase * 1.3 + levelHeight * 0.23) * 0.18;
			int radiusCeiling = (int) Math.ceil(layerRadius + 0.5);

			for (int localX = -radiusCeiling; localX <= radiusCeiling; localX++) {
				for (int localZ = -radiusCeiling; localZ <= radiusCeiling; localZ++) {
					double xDistance = platform.getX() + localX + 0.5 - centerX;
					double zDistance = platform.getZ() + localZ + 0.5 - centerZ;
					double edgeAngle = Math.atan2(zDistance, xDistance);
					double organicRadius = layerRadius * (
						1.0 + Math.sin(edgeAngle * 3.0 + phase + levelHeight * 0.24) * 0.20
							+ Math.cos(edgeAngle * 5.0 - phase + levelHeight * 0.16) * 0.11
					);
					if (xDistance * xDistance + zDistance * zDistance > organicRadius * organicRadius) {
						continue;
					}
					position.set(platform.getX() + localX, platform.getY() - ROOT_EMBED_DEPTH + 1 + levelHeight, platform.getZ() + localZ);
					if (level.isEmptyBlock(position)) {
						level.setBlock(position, Blocks.NETHERRACK.defaultBlockState(), 3);
					}
				}
			}
		}
		placeFloorRoot(level, platform, platformRadius, phase);
	}

	private static void placeCeilingRoot(WorldGenLevel level, BlockPos surface, double radius, double phase) {
		double rootRadius = Math.max(1.5, radius * 1.45);
		int radiusCeiling = (int) Math.ceil(rootRadius + 0.5);
		BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
		for (int localX = -radiusCeiling; localX <= radiusCeiling; localX++) {
			for (int localZ = -radiusCeiling; localZ <= radiusCeiling; localZ++) {
				double distance = Math.sqrt(localX * localX + localZ * localZ);
				double angle = Math.atan2(localZ, localX);
				double organicRadius = rootRadius * (
					1.0 + Math.sin(angle * 3.0 + phase) * 0.20 + Math.cos(angle * 5.0 - phase) * 0.12
				);
				if (distance > organicRadius) {
					continue;
				}
				double centerWeight = Math.max(0.0, 1.0 - distance / organicRadius);
				int hangingDepth = 1 + (int) Math.round(centerWeight * 3.5
					+ Math.max(0.0, Math.sin(angle * 4.0 + phase) * 1.4));
				for (int depth = 1; depth <= hangingDepth; depth++) {
					position.set(surface.getX() + localX, surface.getY() - depth, surface.getZ() + localZ);
					if (level.isEmptyBlock(position)) {
						level.setBlock(position, Blocks.NETHERRACK.defaultBlockState(), 3);
					}
				}
			}
		}
	}

	private static void placeFloorRoot(WorldGenLevel level, BlockPos surface, double radius, double phase) {
		double rootRadius = Math.max(1.7, radius * 1.42);
		int radiusCeiling = (int) Math.ceil(rootRadius + 0.5);
		BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
		for (int localX = -radiusCeiling; localX <= radiusCeiling; localX++) {
			for (int localZ = -radiusCeiling; localZ <= radiusCeiling; localZ++) {
				double distance = Math.sqrt(localX * localX + localZ * localZ);
				double angle = Math.atan2(localZ, localX);
				double organicRadius = rootRadius * (
					1.0 + Math.sin(angle * 3.0 + phase + 0.7) * 0.22 + Math.cos(angle * 5.0 - phase) * 0.10
				);
				if (distance > organicRadius) {
					continue;
				}
				double centerWeight = Math.max(0.0, 1.0 - distance / organicRadius);
				int rise = 1 + (int) Math.round(centerWeight * 3.5
					+ Math.max(0.0, Math.cos(angle * 4.0 - phase) * 1.2));
				for (int height = 1; height <= rise; height++) {
					position.set(surface.getX() + localX, surface.getY() + height, surface.getZ() + localZ);
					if (level.isEmptyBlock(position)) {
						level.setBlock(position, Blocks.NETHERRACK.defaultBlockState(), 3);
					}
				}
			}
		}
	}

	private static void placeSupportPlatform(
		WorldGenLevel level,
		RandomSource random,
		BlockPos center,
		double radius,
		double phase
	) {
		int thickness = 6 + random.nextInt(5);
		BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
		for (int depth = 0; depth < thickness; depth++) {
			double progress = depth / (double) thickness;
			double layerRadius = radius * (1.0 - progress * 0.45);
			int radiusCeiling = (int) Math.ceil(layerRadius + 0.5);
			for (int localX = -radiusCeiling; localX <= radiusCeiling; localX++) {
				for (int localZ = -radiusCeiling; localZ <= radiusCeiling; localZ++) {
					double distance = Math.sqrt(localX * localX + localZ * localZ);
					double angle = Math.atan2(localZ, localX);
					double organicRadius = layerRadius * (
						1.0 + Math.sin(angle * 3.0 + phase + depth * 0.36) * 0.22
							+ Math.cos(angle * 5.0 - phase + depth * 0.20) * 0.12
					);
					if (distance > organicRadius) {
						continue;
					}
					position.set(center.getX() + localX, center.getY() - depth, center.getZ() + localZ);
					if (level.isEmptyBlock(position)) {
						level.setBlock(position, Blocks.NETHERRACK.defaultBlockState(), 3);
					}
				}
			}
		}
	}

	private static BlockPos findCeilingAnchor(WorldGenLevel level, int x, int z) {
		for (int y = CEILING_ROOT_Y; y >= NetherVerticalLayout.MIN_CEILING_ANCHOR; y--) {
			BlockPos position = new BlockPos(x, y, z);
			if (level.getBlockState(position).isSolid() && level.isEmptyBlock(position.below())) {
				return position;
			}
		}
		return null;
	}

	private static boolean isNarrowPlatformCrack(WorldGenLevel level, int x, int z) {
		int nearbyPlatforms = 0;
		int[][] offsets = {
			{6, 0}, {-6, 0}, {0, 6}, {0, -6}, {5, 5}, {5, -5}, {-5, 5}, {-5, -5}
		};
		for (int[] offset : offsets) {
			if (findPlatformAnchor(level, x + offset[0], z + offset[1]) != null) {
				nearbyPlatforms++;
			}
		}
		return nearbyPlatforms >= 5;
	}

	private static BlockPos findPlatformAnchor(WorldGenLevel level, int x, int z) {
		for (int y = FLOOR_ROOT_Y + 12; y >= NetherVerticalLayout.MIN_UPPER_PLATFORM_ANCHOR; y--) {
			BlockPos position = new BlockPos(x, y, z);
			if (level.getBlockState(position).isSolid() && level.isEmptyBlock(position.above())) {
				return position;
			}
		}
		return null;
	}

}
