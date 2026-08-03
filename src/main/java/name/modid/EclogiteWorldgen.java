package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

public final class EclogiteWorldgen {
	private static final ThreadLocal<Boolean> STRUCTURE_PLACEMENT = ThreadLocal.withInitial(() -> false);
	private static final int FULL_ECLOGITE_Y = -40;
	private static final int TRANSITION_TOP_Y = -24;
	private static final int ORE_LAYER_Y = -32;
	private static final int CAVERN_MIN_Y = -61;
	private static final int CAVERN_MAX_Y = -39;
	private static final SimplexNoise CAVERN_SHAPE_NOISE = new SimplexNoise(RandomSource.create(820482071L));
	private static final SimplexNoise CAVERN_HEIGHT_NOISE = new SimplexNoise(RandomSource.create(918273645L));
	private static final SimplexNoise CAVERN_DETAIL_NOISE = new SimplexNoise(RandomSource.create(772649103L));
	private static final SimplexNoise PILLAR_NOISE = new SimplexNoise(RandomSource.create(418250967L));
	private static final SimplexNoise TOUGH_BASALT_NOISE = new SimplexNoise(RandomSource.create(309158271L));
	private static final SimplexNoise BASALT_PATCH_NOISE = new SimplexNoise(RandomSource.create(513937841L));
	private static final SimplexNoise BLACKSTONE_PATCH_NOISE = new SimplexNoise(RandomSource.create(287415639L));

	private EclogiteWorldgen() {
	}

	public static BlockState replaceTerrain(BlockState state, BlockPos position) {
		return replaceTerrain(state, position, true);
	}

	public static BlockState replaceTerrain(BlockState state, BlockPos position, boolean carveLowerCavern) {
		if (state.is(Blocks.DEEPSLATE)) {
			if (carveLowerCavern && shouldCarveLowerCavern(position)) {
				return Blocks.AIR.defaultBlockState();
			}
			if (shouldBecomeEclogite(position)) {
				return eclogiteLayerState(position);
			}
		}
		if (state.is(Blocks.GRAVEL) && shouldBecomeEclogite(position)) {
			return eclogiteLayerState(position);
		}
		return replaceOre(state, position);
	}

	public static BlockState replaceOre(BlockState state, BlockPos position) {
		if (position.getY() > ORE_LAYER_Y) {
			return state;
		}
		return replaceDeepslateOre(state);
	}

	public static BlockState replaceDeepslateOre(BlockState state) {
		if (state.is(Blocks.DEEPSLATE_IRON_ORE)) {
			return Overcharged.ECLOGITE_IRON_ORE.defaultBlockState();
		}
		if (state.is(Blocks.DEEPSLATE_GOLD_ORE)) {
			return Overcharged.ECLOGITE_GOLD_ORE.defaultBlockState();
		}
		if (state.is(Blocks.DEEPSLATE_REDSTONE_ORE)) {
			return Overcharged.ECLOGITE_REDSTONE_ORE.defaultBlockState();
		}
		if (state.is(Blocks.DEEPSLATE_LAPIS_ORE)) {
			return Overcharged.ECLOGITE_LAPIS_ORE.defaultBlockState();
		}
		if (state.is(Blocks.DEEPSLATE_DIAMOND_ORE)) {
			return Overcharged.ECLOGITE_DIAMOND_ORE.defaultBlockState();
		}
		if (state.is(Blocks.DEEPSLATE_EMERALD_ORE)) {
			return Overcharged.ECLOGITE_EMERALD_ORE.defaultBlockState();
		}
		return state;
	}

	public static BlockState stateForOreReplacementTest(BlockState state) {
		return state.is(Overcharged.ECLOGITE) ? Blocks.DEEPSLATE.defaultBlockState() : state;
	}

	public static boolean isLowerCavernOpen(BlockPos position) {
		return shouldCarveLowerCavern(position);
	}

	public static void beginStructurePlacement() {
		STRUCTURE_PLACEMENT.set(true);
	}

	public static void endStructurePlacement() {
		STRUCTURE_PLACEMENT.remove();
	}

	public static boolean isPlacingStructure() {
		return STRUCTURE_PLACEMENT.get();
	}

	private static boolean shouldBecomeEclogite(BlockPos position) {
		int y = position.getY();
		if (y <= FULL_ECLOGITE_Y) {
			return true;
		}
		if (y > TRANSITION_TOP_Y) {
			return false;
		}

		double chance = (TRANSITION_TOP_Y - y) / (double) (TRANSITION_TOP_Y - FULL_ECLOGITE_Y);
		double transitionNoise = (CAVERN_DETAIL_NOISE.getValue(
			position.getX() / 15.0,
			position.getY() / 15.0,
			position.getZ() / 15.0
		) + 1.0) / 2.0;
		return transitionNoise < chance;
	}

	private static boolean isToughBasaltPatch(BlockPos position) {
		return TOUGH_BASALT_NOISE.getValue(
			position.getX() / 13.0,
			position.getY() / 9.0,
			position.getZ() / 13.0
		) > 0.82;
	}

	private static boolean isBasaltPatch(BlockPos position) {
		return BASALT_PATCH_NOISE.getValue(
			position.getX() / 46.0,
			position.getY() / 28.0,
			position.getZ() / 46.0
		) > 0.60;
	}

	private static boolean isBlackstonePatch(BlockPos position) {
		return BLACKSTONE_PATCH_NOISE.getValue(
			position.getX() / 40.0,
			position.getY() / 24.0,
			position.getZ() / 40.0
		) > 0.66;
	}

	private static BlockState eclogiteLayerState(BlockPos position) {
		if (isBlackstonePatch(position)) {
			return Blocks.BLACKSTONE.defaultBlockState();
		}
		if (isBasaltPatch(position)) {
			return Blocks.BASALT.defaultBlockState();
		}
		return isToughBasaltPatch(position)
			? Overcharged.TOUGH_BASALT.defaultBlockState()
			: Overcharged.ECLOGITE.defaultBlockState();
	}

	private static boolean shouldCarveLowerCavern(BlockPos position) {
		int y = position.getY();
		if (y <= CAVERN_MIN_Y || y >= CAVERN_MAX_Y) {
			return false;
		}

		double x = position.getX();
		double z = position.getZ();
		double warpX = CAVERN_DETAIL_NOISE.getValue(x / 94.0, y / 36.0, z / 94.0) * 18.0;
		double warpZ = CAVERN_DETAIL_NOISE.getValue((x + 200.0) / 94.0, y / 36.0, (z - 200.0) / 94.0) * 18.0;
		double cavernShape = CAVERN_SHAPE_NOISE.getValue((x + warpX) / 72.0, (z + warpZ) / 72.0)
			+ CAVERN_HEIGHT_NOISE.getValue(x / 54.0, y / 27.0, z / 54.0) * 0.28;
		if (cavernShape < -0.32) {
			return false;
		}

		double centerY = -50.0 + CAVERN_HEIGHT_NOISE.getValue(x / 46.0, z / 46.0) * 4.5;
		double halfHeight = 5.5 + Math.max(0.0, cavernShape) * 6.0;
		double distanceFromCenter = Math.abs(y - centerY) / halfHeight;
		if (distanceFromCenter >= 1.0) {
			return false;
		}

		double surfaceDetail = CAVERN_DETAIL_NOISE.getValue(x / 20.0, y / 13.0, z / 20.0) * 0.32;
		double openSpace = 1.0 - distanceFromCenter + cavernShape * 0.28 + surfaceDetail;
		if (openSpace < 0.24) {
			return false;
		}

		double pillarNoise = PILLAR_NOISE.getValue(x / 25.0, z / 25.0)
			+ CAVERN_DETAIL_NOISE.getValue(x / 11.0, y / 11.0, z / 11.0) * 0.09;
		double pillarThreshold = 0.72 + (1.0 - distanceFromCenter) * 0.19;
		return pillarNoise < pillarThreshold;
	}
}
