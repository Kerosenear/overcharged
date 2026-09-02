package name.modid;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/** Builds the Nether mega-structure on a deterministic 9x9-chunk grid. */
public final class NetherMegaStructure extends Structure {
	public static final MapCodec<NetherMegaStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		settingsCodec(i), NetherMegaConfig.CODEC.optionalFieldOf("planning", NetherMegaConfig.DEFAULT).forGetter(s -> s.planning)
	).apply(i, NetherMegaStructure::new));
	private final NetherMegaConfig planning;
	public static final ResourceKey<Structure> KEY = ResourceKey.create(
		Registries.STRUCTURE,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure")
	);

	public static final int SECTOR_CHUNKS = 9;
	public static final int SUBSECTOR_SIZE = 48;
	public static final int PASSAGE_WIDTH = 6;
	public static final int SECTOR_SIZE = 144;
	public static final int FLOOR_ONE_Y = 46;
	public static final int FLOOR_DELTA_Y = 12;
	public static final int FLOOR_TWO_Y = FLOOR_ONE_Y + FLOOR_DELTA_Y;
	public static final int STAIR_CHANCE_PERCENT = 100;

	private static final int NORTH = 1;
	private static final int EAST = 2;
	private static final int SOUTH = 4;
	private static final int WEST = 8;

	private static final ResourceLocation BRIDGE = template("bridge");
	private static final ResourceLocation CORNER = template("corner");
	private static final ResourceLocation CROSSROADS = template("crossroads");
	private static final ResourceLocation DEAD_END = template("dead_end");
	private static final ResourceLocation STAIRS = template("stairs");
	private static final ResourceLocation THREE_WAY = template("three_way_crossroads");
	static final ResourceLocation PLATFORM = ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/layout/platform");

	public NetherMegaStructure(StructureSettings settings) {
		this(settings, NetherMegaConfig.DEFAULT);
	}

	public NetherMegaStructure(StructureSettings settings, NetherMegaConfig planning) {
		super(settings);
		this.planning = planning;
	}

	public PiecesContainer createConfiguredPieces(StructureTemplateManager manager, ChunkPos anchor, long seed) {
		return createPieces(manager, anchor, seed, planning);
	}

	/** Old-city patches are structural biomes, so their spawn rule follows the planner rather than a vanilla biome tag. */
	public boolean suppressesNaturalMobSpawn(long seed, BlockPos position) {
		int sectorX = Math.floorDiv(position.getX(), SECTOR_SIZE);
		int sectorZ = Math.floorDiv(position.getZ(), SECTOR_SIZE);
		return NetherMegaPlanner.get(seed, planning).biome(sectorX, sectorZ).equals("old_city");
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		// Starts are created on exact sector anchors by ChunkGeneratorMixin.
		return Optional.empty();
	}

	@Override
	public StructureType<?> type() {
		return Overcharged.NETHER_MEGA_STRUCTURE_TYPE;
	}

	public static PiecesContainer createPieces(
		StructureTemplateManager templateManager,
		ChunkPos anchorChunk,
		long worldSeed
	) {
		return createPieces(templateManager, anchorChunk, worldSeed, NetherMegaConfig.DEFAULT);
	}

	static PiecesContainer createPieces(StructureTemplateManager templateManager, ChunkPos anchorChunk, long worldSeed, NetherMegaConfig config) {
		int sectorX = Math.floorDiv(anchorChunk.x, SECTOR_CHUNKS);
		int sectorZ = Math.floorDiv(anchorChunk.z, SECTOR_CHUNKS);
		NetherMegaPlanner planner = NetherMegaPlanner.get(worldSeed, config);
		NetherMegaCracks cracks = config.cracks().enabled() ? NetherMegaCracks.get(worldSeed, config.cracks()) : null;
		StructurePiecesBuilder builder = new StructurePiecesBuilder();
		int sectorBlockX = sectorX * SECTOR_SIZE;
		int sectorBlockZ = sectorZ * SECTOR_SIZE;
		for (int side : new int[]{1,2}) for (int lane = 0; lane < 3; lane++) {
			int tx = sectorX*3 + (side == 1 ? -1 : lane), tz = sectorZ*3 + (side == 1 ? lane : -1);
			var tile = planner.tile(tx,tz); if (tile == null || !tile.platform()) continue;
			var foundation = planner.foundation(tx,tz);
			if (foundation == null || !foundation.template().equals(NetherMegaSolids.FULL) || foundation.solidMask() <= 0 || (foundation.solidMask() & 1 << side) != 0) continue;
			var spec = new NetherMegaSupports.Spec(tile.mask(),tile.low(),tile.floorY(),true,foundation.solidMask(),false).withPattern(planner.solidPattern(tx,tz));
			builder.addPiece(NetherMegaPiece.solidFacade(templateManager,new BlockPos(sectorBlockX+(side == 1 ? 0 : lane*48),0,sectorBlockZ+(side == 1 ? lane*48 : 0)),spec,side,cracks));
		}
		if (isEmptySector(worldSeed,sectorX,sectorZ,config.layout())) return builder.build();
		for (int tileZ = 0; tileZ < 3; tileZ++) {
			for (int tileX = 0; tileX < 3; tileX++) {
				var tile = planner.tile(sectorX * 3 + tileX, sectorZ * 3 + tileZ);
				if (tile == null) {
					var remnant = NetherMegaRemnants.plan(worldSeed, planner, config, sectorX * 3 + tileX, sectorZ * 3 + tileZ);
					if (remnant != null) builder.addPiece(NetherMegaPiece.remnant(templateManager,
						new BlockPos(sectorBlockX + tileX * 48, 0, sectorBlockZ + tileZ * 48), remnant, cracks));
					continue;
				}
				ResourceLocation templateId = tile.template();
				Rotation rotation = tile.platform() ? Rotation.NONE : rotationForMask(tile.mask(), tile.low());
				int y = tile.floorY();
				BlockPos placement = placementFor(
					templateId,
					rotation,
					sectorBlockX + tileX * SUBSECTOR_SIZE,
					sectorBlockZ + tileZ * SUBSECTOR_SIZE,
					y
				);
				var support = planner.foundation(sectorX * 3 + tileX, sectorZ * 3 + tileZ);
				NetherMegaArchitecture.Spec architecture = planner.architecture(sectorX * 3 + tileX, sectorZ * 3 + tileZ);
				if (support == null && architecture != null && NetherMegaRooms.select(architecture, config.rooms()) != 0)
					support = planner.roomFoundation(sectorX * 3 + tileX, sectorZ * 3 + tileZ);
				if (architecture != null) architecture = architecture.withFoundation(support == null ? null : support.template());
				var decorations = NetherMegaDecor.placements(worldSeed, planner, sectorX * 3 + tileX, sectorZ * 3 + tileZ, tile, architecture, config.decor());
				var assembly = architecture == null ? null : NetherMegaAssembly.spec(architecture, config.rooms(), decorations,y);
				if (assembly != null && assembly.rooms() != 0)
					assembly = assembly.withTowerRooms(planner.crystalTowerRooms(sectorX * 3 + tileX, sectorZ * 3 + tileZ));
				if (support != null) {
					builder.addPiece(new NetherMegaPiece(templateManager, support.template(),
						new BlockPos(sectorBlockX + tileX * SUBSECTOR_SIZE, 0, sectorBlockZ + tileZ * SUBSECTOR_SIZE),
						tile.narrow() ? NetherMegaSupports.Spec.narrow(tile.mask(), y) : new NetherMegaSupports.Spec(tile.mask(), tile.low(), y, tile.platform(), support.solidMask(), false,
							planner.profile(tile).foundations(config).densePillars7() && support.template().equals(NetherMegaPlanner.base("pillars_7/pillars_7")),
							planner.profile(tile).foundations(config).densePillars3() && support.template().equals(NetherMegaPlanner.base("pillars_3/pillars_3"))).withPattern(planner.solidPattern(sectorX*3+tileX,sectorZ*3+tileZ)), cracks).withFoundationAssembly(templateManager, assembly));
				}
				if (architecture != null) {
					builder.addPiece(NetherMegaPiece.assembled(templateManager, templateId,
						new BlockPos(sectorBlockX + tileX * SUBSECTOR_SIZE, y, sectorBlockZ + tileZ * SUBSECTOR_SIZE),
						assembly, cracks));
				} else builder.addPiece(tile.narrow()
					? NetherMegaPiece.narrow(templateManager, templateId, new BlockPos(sectorBlockX + tileX * SUBSECTOR_SIZE, y, sectorBlockZ + tileZ * SUBSECTOR_SIZE), tile.mask(), cracks)
					: new NetherMegaPiece(templateManager, templateId, placement, rotation, cracks));
				for (var decor : decorations) {
					if (architecture != null && NetherMegaDecor.erodes(decor.template())) continue;
					if (templateManager.get(decor.template()).filter(t -> t.getSize().getX() > 0).isEmpty()) continue;
					BlockPos local = decor.localOrigin();
					builder.addPiece(NetherMegaPiece.decor(templateManager, decor.template(),
						new BlockPos(sectorBlockX + tileX * SUBSECTOR_SIZE + local.getX(), y + 1 + local.getY(),
							sectorBlockZ + tileZ * SUBSECTOR_SIZE + local.getZ()), decor.rotation(), decor.variant(), cracks));
				}
				var loot = NetherMegaLoot.plan(worldSeed, sectorX * 3 + tileX, sectorZ * 3 + tileZ, tile, config.loot(), assembly, decorations, templateManager::getOrCreate);
				if (!loot.chests().isEmpty()) builder.addPiece(NetherMegaPiece.loot(templateManager, templateId,
					new BlockPos(sectorBlockX + tileX * 48, y, sectorBlockZ + tileZ * 48), loot));
			}
		}
		return builder.build();
	}

	public static boolean isEmptySector(long seed, int sectorX, int sectorZ) {
		return isEmptySector(seed, sectorX, sectorZ, NetherMegaConfig.DEFAULT.layout());
	}

	static boolean isEmptySector(long seed, int sectorX, int sectorZ, NetherMegaConfig.Layout config) {
		long clusterKey = mix(seed ^ 0x4D4547415F434C55L, Math.floorDiv(sectorX, 3), Math.floorDiv(sectorZ, 3));
		if (unit(clusterKey) < config.emptyCluster()) return true;
		long horizontalLine = mix(seed ^ 0x484F52495A4F4E54L, Math.floorDiv(sectorZ, 4), 0x51A7);
		if (unit(horizontalLine) < config.emptyHorizontal()) return true;
		long verticalLine = mix(seed ^ 0x564552544943414CL, Math.floorDiv(sectorX, 4), 0xA19D);
		if (unit(verticalLine) < config.emptyVertical()) return true;
		return unit(mix(seed ^ 0x424153455F454D50L, sectorX, sectorZ)) < config.emptySector();
	}

	static Layout createLayout(long seed, int sectorX, int sectorZ) {
		return createLayout(seed, sectorX, sectorZ, STAIR_CHANCE_PERCENT);
	}

	// The explicit probability also lets regression checks compare with the old
	// 15% policy on exactly the same seeds and horizontal layouts.
	static Layout createLayout(long seed, int sectorX, int sectorZ, int stairChancePercent) {
		return createLayout(seed, sectorX, sectorZ, NetherMegaConfig.DEFAULT.layout(), stairChancePercent, null);
	}

	static Layout createLayout(long seed, int sectorX, int sectorZ, NetherMegaConfig.Layout config,
		double stairChancePercent, boolean[][] platforms) {
		return createLayout(seed, sectorX, sectorZ, config, config, NetherMegaBiomes.Profile.DEFAULT, stairChancePercent, platforms, 15, 15);
	}

	static Layout createBiomeLayout(long seed, int sectorX, int sectorZ, NetherMegaConfig config,
		NetherMegaBiomes.Profile biome, double stairChancePercent, boolean[][] platforms) {
		return createBiomeLayout(seed, sectorX, sectorZ, config, biome, stairChancePercent, platforms, 15, 15);
	}

	static Layout createBiomeLayout(long seed, int sectorX, int sectorZ, NetherMegaConfig config,
		NetherMegaBiomes.Profile biome, double stairChancePercent, boolean[][] platforms, int sameBiomeNeighbours) {
		return createBiomeLayout(seed, sectorX, sectorZ, config, biome, stairChancePercent, platforms, sameBiomeNeighbours, 15);
	}

	static Layout createBiomeLayout(long seed, int sectorX, int sectorZ, NetherMegaConfig config,
		NetherMegaBiomes.Profile biome, double stairChancePercent, boolean[][] platforms, int sameBiomeNeighbours, int allowedNeighbours) {
		return createLayout(seed, sectorX, sectorZ, biome.layout(config), config.layout(), biome, stairChancePercent, platforms,
			sameBiomeNeighbours, allowedNeighbours);
	}

	private static Layout createLayout(long seed, int sectorX, int sectorZ, NetherMegaConfig.Layout config,
		NetherMegaConfig.Layout global, NetherMegaBiomes.Profile biome, double stairChancePercent, boolean[][] platforms,
		int sameBiomeNeighbours, int allowedNeighbours) {
		boolean[][] active = new boolean[3][3];
		boolean[][] required = new boolean[3][3];
		int[][] external = new int[3][3];
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) active[z][x] = true;

		int allowedExternal = externalMask(seed, sectorX, sectorZ, global, biome.elongated(), sameBiomeNeighbours, allowedNeighbours);
		for (int side = 0; side < NetherMegaPlanner.SIDES.length; side++) if ((allowedExternal & 1 << side) != 0)
			addExternalConnection(seed, sectorX, sectorZ, NetherMegaPlanner.SIDES[side], active, required, external, global);

		Random random = new Random(mix(seed ^ 0x535542534543544FL, sectorX, sectorZ));
		int targetEmpty = random.nextInt(config.maxEmptyCells() + 1);
		List<Cell> candidates = new ArrayList<>();
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if (!required[z][x]) candidates.add(new Cell(x, z));
		Collections.shuffle(candidates, random);
		if (targetEmpty > 0 && !candidates.isEmpty()) {
			int pattern = random.nextInt(100);
			if (pattern < config.emptyCellCluster() * 100) {
				markCluster(active, required, candidates.get(0), targetEmpty, random);
			} else if (pattern < (config.emptyCellCluster() + config.emptyCellLine()) * 100) {
				markLine(active, required, candidates, targetEmpty, random);
			} else {
				for (Cell cell : candidates) {
					if (targetEmpty-- <= 0) break;
					active[cell.z][cell.x] = false;
				}
			}
		}

		removeIsolatedTiles(active, required, external);
		reconnectLocalComponents(active, config.reconnectDisconnectedChance(), random);
		if (!containsActive(active)) {
			active[1][1] = true;
			active[1][2] = true;
		}

		if (biome.sparsePaths()) selectSparse(active, required, external, config, biome, random);
		int[][] masks = new int[3][3];
		for (int z = 0; z < 3; z++) {
			for (int x = 0; x < 3; x++) {
				if (!active[z][x]) continue;
				int mask = external[z][x];
				if (z > 0 && active[z - 1][x]) mask |= NORTH;
				if (x < 2 && active[z][x + 1]) mask |= EAST;
				if (z < 2 && active[z + 1][x]) mask |= SOUTH;
				if (x > 0 && active[z][x - 1]) mask |= WEST;
				masks[z][x] = mask;
			}
		}

		boolean[][] floorTwo = new boolean[3][3];
		int stairX = -1;
		int stairZ = -1;
		Direction stairLowDirection = null;
		if (random.nextInt(100) < stairChancePercent) {
			List<StairChoice> stairCandidates = new ArrayList<>();
			for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				if (platforms != null && platforms[z][x]) continue;
				int mask = masks[z][x];
				if ((mask == (NORTH | SOUTH) || mask == (EAST | WEST))
					&& external[z][x] == 0 && isArticulation(active, x, z)) {
					List<Direction> directions = directionsForMask(mask);
					for (Direction lowDirection : directions) {
						Direction highDirection = lowDirection == directions.get(0) ? directions.get(1) : directions.get(0);
						boolean[][] candidateFloorTwo = new boolean[3][3];
						floodComponent(
							active,
							x + highDirection.getStepX(),
							z + highDirection.getStepZ(),
							x,
							z,
							candidateFloorTwo
						);
						if (!componentTouchesExternal(candidateFloorTwo, external) && !overlaps(candidateFloorTwo, platforms)) {
							stairCandidates.add(new StairChoice(x, z, lowDirection));
						}
					}
				}
			}
			Collections.shuffle(stairCandidates, random);
			if (!stairCandidates.isEmpty()) {
				StairChoice stair = stairCandidates.get(0);
				stairX = stair.x;
				stairZ = stair.z;
				stairLowDirection = stair.lowDirection;
				List<Direction> directions = directionsForMask(masks[stairZ][stairX]);
				Direction highDirection = stairLowDirection == directions.get(0) ? directions.get(1) : directions.get(0);
				floodComponent(active, stairX + highDirection.getStepX(), stairZ + highDirection.getStepZ(), stairX, stairZ, floorTwo);
			}
		}
		return new Layout(active, masks, floorTwo, stairX, stairZ, stairLowDirection);
	}

	private static boolean overlaps(boolean[][] a, boolean[][] b) {
		if (b == null) return false;
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if (a[z][x] && b[z][x]) return true;
		return false;
	}

	/** Enumerate the tiny 3x3 occupancy graph. Keep every shared exit connected,
	 * penalize junctions, and use seeded variation among sparse alternatives. */
	private static void selectSparse(boolean[][] active, boolean[][] required, int[][] external,
		NetherMegaConfig.Layout config, NetherMegaBiomes.Profile biome, Random random) {
		int requiredBits = 0, winner = 511;
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if (required[z][x]) requiredBits |= 1 << (z * 3 + x);
		double best = Double.POSITIVE_INFINITY;
		for (int subset = 1; subset < 512; subset++) {
			if ((subset & requiredBits) != requiredBits || Integer.bitCount(subset) < Math.max(2, 9 - config.maxEmptyCells())) continue;
			int reached = Integer.lowestOneBit(subset), previous;
			do {
				previous = reached;
				for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if ((reached & 1 << (z * 3 + x)) != 0) {
					if (x > 0) reached |= subset & 1 << (z * 3 + x - 1);
					if (x < 2) reached |= subset & 1 << (z * 3 + x + 1);
					if (z > 0) reached |= subset & 1 << ((z - 1) * 3 + x);
					if (z < 2) reached |= subset & 1 << ((z + 1) * 3 + x);
				}
			} while (reached != previous);
			if (reached != subset) continue;
			if (biome.elongated()) {
				int edges = 0, maximumDegree = 0;
				for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if ((subset & 1 << (z * 3 + x)) != 0) {
					int internalDegree = 0;
					if (x > 0 && (subset & 1 << (z * 3 + x - 1)) != 0) internalDegree++;
					if (x < 2 && (subset & 1 << (z * 3 + x + 1)) != 0) internalDegree++;
					if (z > 0 && (subset & 1 << ((z - 1) * 3 + x)) != 0) internalDegree++;
					if (z < 2 && (subset & 1 << ((z + 1) * 3 + x)) != 0) internalDegree++;
					edges += internalDegree; maximumDegree = Math.max(maximumDegree, internalDegree + Integer.bitCount(external[z][x]));
				}
				if (maximumDegree > 3 || edges / 2 != Integer.bitCount(subset) - 1) continue;
			}
			double score = Integer.bitCount(subset) * biome.cellPenalty() + random.nextDouble() * biome.variation();
			for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if ((subset & 1 << (z * 3 + x)) != 0) {
				int degree = Integer.bitCount(external[z][x]);
				if (x > 0 && (subset & 1 << (z * 3 + x - 1)) != 0) degree++;
				if (x < 2 && (subset & 1 << (z * 3 + x + 1)) != 0) degree++;
				if (z > 0 && (subset & 1 << ((z - 1) * 3 + x)) != 0) degree++;
				if (z < 2 && (subset & 1 << ((z + 1) * 3 + x)) != 0) degree++;
				int extra = Math.max(0, degree - 2);
				score += extra * extra * biome.junctionPenalty();
			}
			if (score < best) { best = score; winner = subset; }
		}
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) active[z][x] = (winner & 1 << (z * 3 + x)) != 0;
	}

	static int externalMask(long seed, int sectorX, int sectorZ, NetherMegaConfig.Layout config,
		boolean elongated, int sameBiomeNeighbours, int allowedNeighbours) {
		if (!elongated) return allowedNeighbours;
		List<Direction> preferred = new ArrayList<>(), fallback = new ArrayList<>();
		for (int i = 0; i < NetherMegaPlanner.SIDES.length; i++) {
			Direction direction = NetherMegaPlanner.SIDES[i];
			if ((allowedNeighbours & 1 << i) == 0
				|| isEmptySector(seed, sectorX + direction.getStepX(), sectorZ + direction.getStepZ(), config)) continue;
			((sameBiomeNeighbours & 1 << i) != 0 ? preferred : fallback).add(direction);
		}
		Comparator<Direction> order = Comparator.comparingLong(d -> mix(seed ^ 0x5049504558455849L,
			sectorX * 4L + d.ordinal(), sectorZ));
		preferred.sort(order); fallback.sort(order); int result = 0;
		for (Direction d : preferred) if (Integer.bitCount(result) < 2) result |= bitFor(d);
		for (Direction d : fallback) if (Integer.bitCount(result) < 2) result |= bitFor(d);
		return result;
	}

	private static void addExternalConnection(long seed, int sectorX, int sectorZ, Direction direction, boolean[][] active, boolean[][] required, int[][] external, NetherMegaConfig.Layout config) {
		int neighbourX = sectorX + direction.getStepX();
		int neighbourZ = sectorZ + direction.getStepZ();
		if (isEmptySector(seed, neighbourX, neighbourZ, config)) return;
		long edgeKey = direction.getAxis() == Direction.Axis.X
			? mix(seed ^ 0x454447455F585F53L, Math.min(sectorX, neighbourX), sectorZ)
			: mix(seed ^ 0x454447455F5A5F53L, sectorX, Math.min(sectorZ, neighbourZ));
		int slot = (int) Math.floorMod(edgeKey, 3);
		int x = direction.getAxis() == Direction.Axis.Z ? slot : (direction == Direction.EAST ? 2 : 0);
		int z = direction.getAxis() == Direction.Axis.X ? slot : (direction == Direction.SOUTH ? 2 : 0);
		active[z][x] = true;
		required[z][x] = true;
		external[z][x] |= bitFor(direction);
	}

	private static void markCluster(boolean[][] active, boolean[][] required, Cell start, int count, Random random) {
		ArrayDeque<Cell> frontier = new ArrayDeque<>();
		frontier.add(start);
		while (!frontier.isEmpty() && count > 0) {
			Cell cell = frontier.removeFirst();
			if (!active[cell.z][cell.x] || required[cell.z][cell.x]) continue;
			active[cell.z][cell.x] = false;
			count--;
			List<Cell> neighbours = neighbours(cell.x, cell.z);
			Collections.shuffle(neighbours, random);
			frontier.addAll(neighbours);
		}
	}

	private static void markLine(boolean[][] active, boolean[][] required, List<Cell> candidates, int count, Random random) {
		for (Cell start : candidates) for (Direction direction : shuffledDirections(random)) {
			List<Cell> line = new ArrayList<>();
			int x = start.x;
			int z = start.z;
			while (x >= 0 && x < 3 && z >= 0 && z < 3 && line.size() < count) {
				if (!required[z][x] && active[z][x]) line.add(new Cell(x, z));
				x += direction.getStepX();
				z += direction.getStepZ();
			}
			if (!line.isEmpty()) {
				for (Cell cell : line) active[cell.z][cell.x] = false;
				return;
			}
		}
	}

	private static void removeIsolatedTiles(boolean[][] active, boolean[][] required, int[][] external) {
		boolean changed;
		do {
			changed = false;
			for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				if (!active[z][x] || required[z][x] || external[z][x] != 0) continue;
				boolean neighbour = (z > 0 && active[z - 1][x]) || (x < 2 && active[z][x + 1])
					|| (z < 2 && active[z + 1][x]) || (x > 0 && active[z][x - 1]);
				if (!neighbour) {
					active[z][x] = false;
					changed = true;
				}
			}
		} while (changed);
	}

	/** Most tiny cut-off islands are artifacts of deleting cells independently
	 * inside a 3x3 sector. Reopen the shortest one/two-cell route for a configured
	 * fraction of those islands; a minority is retained as intentional ruins. */
	private static void reconnectLocalComponents(boolean[][] active, double chance, Random random) {
		List<Set<Cell>> components = activeComponents(active);
		if (components.size() < 2 || chance <= 0) return;
		components.sort(Comparator.comparingInt(Set<Cell>::size).reversed()); Set<Cell> joined = new HashSet<>(components.get(0));
		for (int index = 1; index < components.size(); index++) {
			Set<Cell> island = components.get(index);
			if (random.nextDouble() >= chance) continue;
			Cell from = null, to = null; int distance = Integer.MAX_VALUE;
			for (Cell a : joined) for (Cell b : island) {
				int d = Math.abs(a.x - b.x) + Math.abs(a.z - b.z);
				if (d < distance) { distance = d; from = a; to = b; }
			}
			int x = from.x, z = from.z; boolean xFirst = random.nextBoolean();
			while (x != to.x || z != to.z) {
				if ((xFirst && x != to.x) || z == to.z) x += Integer.signum(to.x - x); else z += Integer.signum(to.z - z);
				active[z][x] = true; joined.add(new Cell(x, z));
			}
			joined.addAll(island);
		}
	}
	private static List<Set<Cell>> activeComponents(boolean[][] active) {
		boolean[][] seen = new boolean[3][3]; List<Set<Cell>> result = new ArrayList<>();
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if (active[z][x] && !seen[z][x]) {
			Set<Cell> component = new HashSet<>(); ArrayDeque<Cell> queue = new ArrayDeque<>(); queue.add(new Cell(x, z)); seen[z][x] = true;
			while (!queue.isEmpty()) { Cell cell = queue.removeFirst(); component.add(cell);
				for (Cell next : neighbours(cell.x, cell.z)) if (active[next.z][next.x] && !seen[next.z][next.x]) { seen[next.z][next.x] = true; queue.add(next); }
			}
			result.add(component);
		}
		return result;
	}

	private static boolean isArticulation(boolean[][] active, int removedX, int removedZ) {
		int total = 0;
		Cell start = null;
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if (active[z][x] && !(x == removedX && z == removedZ)) {
			total++;
			if (start == null) start = new Cell(x, z);
		}
		if (start == null) return false;
		boolean[][] visited = new boolean[3][3];
		ArrayDeque<Cell> queue = new ArrayDeque<>();
		queue.add(start);
		visited[start.z][start.x] = true;
		int reached = 0;
		while (!queue.isEmpty()) {
			Cell cell = queue.removeFirst();
			reached++;
			for (Cell neighbour : neighbours(cell.x, cell.z)) if (active[neighbour.z][neighbour.x]
				&& !(neighbour.x == removedX && neighbour.z == removedZ) && !visited[neighbour.z][neighbour.x]) {
				visited[neighbour.z][neighbour.x] = true;
				queue.addLast(neighbour);
			}
		}
		return reached < total;
	}

	private static void floodComponent(boolean[][] active, int startX, int startZ, int removedX, int removedZ, boolean[][] output) {
		if (startX < 0 || startX >= 3 || startZ < 0 || startZ >= 3 || !active[startZ][startX]) return;
		ArrayDeque<Cell> queue = new ArrayDeque<>();
		queue.add(new Cell(startX, startZ));
		output[startZ][startX] = true;
		while (!queue.isEmpty()) {
			Cell cell = queue.removeFirst();
			for (Cell neighbour : neighbours(cell.x, cell.z)) if (!(neighbour.x == removedX && neighbour.z == removedZ)
				&& active[neighbour.z][neighbour.x] && !output[neighbour.z][neighbour.x]) {
				output[neighbour.z][neighbour.x] = true;
				queue.addLast(neighbour);
			}
		}
	}

	private static boolean componentTouchesExternal(boolean[][] component, int[][] external) {
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
			if (component[z][x] && external[z][x] != 0) return true;
		}
		return false;
	}

	private static List<Cell> neighbours(int x, int z) {
		List<Cell> result = new ArrayList<>(4);
		if (z > 0) result.add(new Cell(x, z - 1));
		if (x < 2) result.add(new Cell(x + 1, z));
		if (z < 2) result.add(new Cell(x, z + 1));
		if (x > 0) result.add(new Cell(x - 1, z));
		return result;
	}

	private static Direction[] shuffledDirections(Random random) {
		List<Direction> directions = new ArrayList<>(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST));
		Collections.shuffle(directions, random);
		return directions.toArray(Direction[]::new);
	}

	private static List<Direction> directionsForMask(int mask) {
		List<Direction> result = new ArrayList<>(2);
		if ((mask & NORTH) != 0) result.add(Direction.NORTH);
		if ((mask & EAST) != 0) result.add(Direction.EAST);
		if ((mask & SOUTH) != 0) result.add(Direction.SOUTH);
		if ((mask & WEST) != 0) result.add(Direction.WEST);
		return result;
	}

	private static ResourceLocation template(String name) {
		return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/layout/" + name + "_small");
	}

	static ResourceLocation templateForMask(int mask, boolean stairs) {
		if (stairs) return STAIRS;
		return switch (Integer.bitCount(mask)) {
			case 1 -> DEAD_END;
			case 2 -> isStraight(mask) ? BRIDGE : CORNER;
			case 3 -> THREE_WAY;
			case 4 -> CROSSROADS;
			default -> throw new IllegalArgumentException("Invalid labyrinth mask: " + mask);
		};
	}

	static Rotation rotationForMask(int mask, Direction low) {
		if (low != null) return rotationForPorts(NORTH, bitFor(low));
		int authored = switch (Integer.bitCount(mask)) {
			case 1 -> NORTH;
			case 2 -> isStraight(mask) ? NORTH | SOUTH : NORTH | WEST;
			case 3 -> NORTH | EAST | WEST;
			default -> 15;
		};
		return rotationForPorts(authored, mask);
	}

	static Rotation rotationForPorts(int authored, int desired) {
		for (Rotation rotation : Rotation.values()) {
			int rotated = 0;
			for (Direction direction : directionsForMask(authored)) rotated |= bitFor(rotation.rotate(direction));
			if (rotated == desired) return rotation;
		}
		throw new IllegalArgumentException("Incompatible port masks " + authored + " / " + desired);
	}

	static Rotation legacyRotationForMask(int mask, Direction stairLowDirection) {
		if (stairLowDirection != null) {
			if (stairLowDirection == Direction.NORTH) return Rotation.NONE;
			if (stairLowDirection == Direction.SOUTH) return Rotation.CLOCKWISE_180;
			if (stairLowDirection == Direction.WEST) return Rotation.COUNTERCLOCKWISE_90;
			return Rotation.CLOCKWISE_90;
		}
		if (Integer.bitCount(mask) == 1) {
			if ((mask & NORTH) != 0) return Rotation.NONE;
			if ((mask & EAST) != 0) return Rotation.CLOCKWISE_90;
			if ((mask & SOUTH) != 0) return Rotation.CLOCKWISE_180;
			return Rotation.COUNTERCLOCKWISE_90;
		}
		if (Integer.bitCount(mask) == 2 && !isStraight(mask)) {
			// The narrow tips of the authored L point EAST and SOUTH. The broad
			// north/west edges are its inner elbow, not connection ports.
			if (mask == (SOUTH | EAST)) return Rotation.NONE;
			if (mask == (SOUTH | WEST)) return Rotation.CLOCKWISE_90;
			if (mask == (NORTH | WEST)) return Rotation.CLOCKWISE_180;
			return Rotation.COUNTERCLOCKWISE_90;
		}
		if (isStraight(mask)) {
			return mask == (EAST | WEST) ? Rotation.CLOCKWISE_90 : Rotation.NONE;
		}
		if (Integer.bitCount(mask) == 3) {
			// The base T has NORTH/SOUTH/EAST ports.
			if ((mask & WEST) == 0) return Rotation.NONE;
			if ((mask & NORTH) == 0) return Rotation.CLOCKWISE_90;
			if ((mask & EAST) == 0) return Rotation.CLOCKWISE_180;
			return Rotation.COUNTERCLOCKWISE_90;
		}
		return Rotation.NONE;
	}

	private static boolean isStraight(int mask) {
		return mask == (NORTH | SOUTH) || mask == (EAST | WEST);
	}

	static BlockPos placementFor(ResourceLocation id, Rotation rotation, int cellX, int cellZ, int y) {
		if (id.getPath().contains("/test_structure/")) return legacyPlacementFor(id, rotation, cellX, cellZ, y);
		int baseX = id.equals(BRIDGE) || id.equals(DEAD_END) || id.equals(STAIRS) ? 21 : 0;
		return rotateCellOrigin(new BlockPos(baseX, 0, 0), rotation).offset(cellX, y, cellZ);
	}

	static ResourceLocation legacyTemplateForMask(int mask, boolean stairs) {
		return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID,
			templateForMask(mask, stairs).getPath().replace("/layout/", "/test_structure/").replace("_small", ""));
	}

	private static BlockPos legacyPlacementFor(ResourceLocation templateId, Rotation rotation, int cellX, int cellZ, int y) {
		int baseX = templateId.getPath().endsWith("/crossroads") ? 0 : 12;
		int baseZ = templateId.getPath().endsWith("/corner") ? 12 : 0;
		return rotateCellOrigin(new BlockPos(baseX, 0, baseZ), rotation).offset(cellX, y, cellZ);
	}

	static BlockPos rotateCellOrigin(BlockPos origin, Rotation rotation) {
		// Rotate the entire virtual 48x48 cell, including the template's offset.
		// Rotating/recentering each cropped bounding box separately shifts the
		// ports, especially at 90/180 degrees. The full cell uses the inclusive
		// maximum (47), keeping every orientation in this cell's own chunks.
		BlockPos rotated = StructureTemplate.transform(origin, Mirror.NONE, rotation, BlockPos.ZERO);
		int max = SUBSECTOR_SIZE - 1;
		int shiftX = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? max : 0;
		int shiftZ = rotation == Rotation.COUNTERCLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? max : 0;
		return rotated.offset(shiftX, 0, shiftZ);
	}

	private static int bitFor(Direction direction) {
		return switch (direction) {
			case NORTH -> NORTH;
			case EAST -> EAST;
			case SOUTH -> SOUTH;
			case WEST -> WEST;
			default -> 0;
		};
	}

	private static boolean containsActive(boolean[][] active) {
		for (boolean[] row : active) for (boolean value : row) if (value) return true;
		return false;
	}

	private static double unit(long value) {
		return (mix64(value) >>> 11) * 0x1.0p-53;
	}

	static long mix(long seed, long x, long z) {
		return mix64(seed + x * 0x9E3779B97F4A7C15L + z * 0xC2B2AE3D27D4EB4FL);
	}

	private static long mix64(long value) {
		value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
		value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
		return value ^ (value >>> 31);
	}

	private record Cell(int x, int z) {}

	private record StairChoice(int x, int z, Direction lowDirection) {}

	record Layout(boolean[][] active, int[][] mask, boolean[][] floorTwo, int stairX, int stairZ, Direction stairLowDirection) {}
}
