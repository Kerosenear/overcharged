package name.modid;

import com.mojang.serialization.MapCodec;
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
import java.util.List;
import java.util.Optional;
import java.util.Random;

/** Builds the Nether mega-structure on a deterministic 9x9-chunk grid. */
public final class NetherMegaStructure extends Structure {
	public static final MapCodec<NetherMegaStructure> CODEC = simpleCodec(NetherMegaStructure::new);
	public static final ResourceKey<Structure> KEY = ResourceKey.create(
		Registries.STRUCTURE,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure")
	);

	public static final int SECTOR_CHUNKS = 9;
	public static final int SUBSECTOR_SIZE = 48;
	public static final int PASSAGE_WIDTH = 24;
	public static final int SECTOR_SIZE = 144;
	public static final int FLOOR_ONE_Y = 46;
	public static final int FLOOR_DELTA_Y = 12;
	public static final int FLOOR_TWO_Y = FLOOR_ONE_Y + FLOOR_DELTA_Y;
	public static final int STAIR_CHANCE_PERCENT = 100;

	private static final int MAX_INITIAL_EMPTY_TILES = 6;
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

	public NetherMegaStructure(StructureSettings settings) {
		super(settings);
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
		int sectorX = Math.floorDiv(anchorChunk.x, SECTOR_CHUNKS);
		int sectorZ = Math.floorDiv(anchorChunk.z, SECTOR_CHUNKS);
		if (isEmptySector(worldSeed, sectorX, sectorZ)) {
			return new StructurePiecesBuilder().build();
		}

		Layout layout = createLayout(worldSeed, sectorX, sectorZ);
		StructurePiecesBuilder builder = new StructurePiecesBuilder();
		int sectorBlockX = sectorX * SECTOR_SIZE;
		int sectorBlockZ = sectorZ * SECTOR_SIZE;
		for (int tileZ = 0; tileZ < 3; tileZ++) {
			for (int tileX = 0; tileX < 3; tileX++) {
				if (!layout.active[tileZ][tileX] || layout.mask[tileZ][tileX] == 0) continue;
				boolean stairs = tileX == layout.stairX && tileZ == layout.stairZ;
				ResourceLocation templateId = templateForMask(layout.mask[tileZ][tileX], stairs);
				Rotation rotation = rotationForMask(
					layout.mask[tileZ][tileX],
					stairs ? layout.stairLowDirection : null
				);
				int y = layout.floorTwo[tileZ][tileX] ? FLOOR_TWO_Y : FLOOR_ONE_Y;
				BlockPos placement = placementFor(
					templateId,
					rotation,
					sectorBlockX + tileX * SUBSECTOR_SIZE,
					sectorBlockZ + tileZ * SUBSECTOR_SIZE,
					y
				);
				ResourceLocation support = NetherMegaSupports.selectTemplate(worldSeed, sectorX, sectorZ, layout, tileX, tileZ);
				if (support != null) {
					builder.addPiece(new NetherMegaPiece(templateManager, support,
						new BlockPos(sectorBlockX + tileX * SUBSECTOR_SIZE, 0, sectorBlockZ + tileZ * SUBSECTOR_SIZE),
						new NetherMegaSupports.Spec(layout.mask[tileZ][tileX], stairs ? layout.stairLowDirection : null, y)));
				}
				builder.addPiece(new NetherMegaPiece(templateManager, templateId, placement, rotation));
			}
		}
		return builder.build();
	}

	public static boolean isEmptySector(long seed, int sectorX, int sectorZ) {
		long clusterKey = mix(seed ^ 0x4D4547415F434C55L, Math.floorDiv(sectorX, 3), Math.floorDiv(sectorZ, 3));
		if (unit(clusterKey) < 0.18) return true;
		long horizontalLine = mix(seed ^ 0x484F52495A4F4E54L, Math.floorDiv(sectorZ, 4), 0x51A7);
		if (unit(horizontalLine) < 0.07) return true;
		long verticalLine = mix(seed ^ 0x564552544943414CL, Math.floorDiv(sectorX, 4), 0xA19D);
		if (unit(verticalLine) < 0.07) return true;
		return unit(mix(seed ^ 0x424153455F454D50L, sectorX, sectorZ)) < 0.16;
	}

	static Layout createLayout(long seed, int sectorX, int sectorZ) {
		return createLayout(seed, sectorX, sectorZ, STAIR_CHANCE_PERCENT);
	}

	// The explicit probability also lets regression checks compare with the old
	// 15% policy on exactly the same seeds and horizontal layouts.
	static Layout createLayout(long seed, int sectorX, int sectorZ, int stairChancePercent) {
		boolean[][] active = new boolean[3][3];
		boolean[][] required = new boolean[3][3];
		int[][] external = new int[3][3];
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) active[z][x] = true;

		addExternalConnection(seed, sectorX, sectorZ, Direction.NORTH, active, required, external);
		addExternalConnection(seed, sectorX, sectorZ, Direction.EAST, active, required, external);
		addExternalConnection(seed, sectorX, sectorZ, Direction.SOUTH, active, required, external);
		addExternalConnection(seed, sectorX, sectorZ, Direction.WEST, active, required, external);

		Random random = new Random(mix(seed ^ 0x535542534543544FL, sectorX, sectorZ));
		int targetEmpty = random.nextInt(MAX_INITIAL_EMPTY_TILES + 1);
		List<Cell> candidates = new ArrayList<>();
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) if (!required[z][x]) candidates.add(new Cell(x, z));
		Collections.shuffle(candidates, random);
		if (targetEmpty > 0 && !candidates.isEmpty()) {
			int pattern = random.nextInt(100);
			if (pattern < 65) {
				markCluster(active, required, candidates.get(0), targetEmpty, random);
			} else if (pattern < 85) {
				markLine(active, required, candidates, targetEmpty, random);
			} else {
				for (Cell cell : candidates) {
					if (targetEmpty-- <= 0) break;
					active[cell.z][cell.x] = false;
				}
			}
		}

		removeIsolatedTiles(active, required, external);
		if (!containsActive(active)) {
			active[1][1] = true;
			active[1][2] = true;
		}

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
						if (!componentTouchesExternal(candidateFloorTwo, external)) {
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

	private static void addExternalConnection(long seed, int sectorX, int sectorZ, Direction direction, boolean[][] active, boolean[][] required, int[][] external) {
		int neighbourX = sectorX + direction.getStepX();
		int neighbourZ = sectorZ + direction.getStepZ();
		if (isEmptySector(seed, neighbourX, neighbourZ)) return;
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
		return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/test_structure/" + name);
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

	static Rotation rotationForMask(int mask, Direction stairLowDirection) {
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

	static BlockPos placementFor(ResourceLocation templateId, Rotation rotation, int cellX, int cellZ, int y) {
		int margin = (SUBSECTOR_SIZE - PASSAGE_WIDTH) / 2;
		int baseX = templateId.equals(CROSSROADS) ? 0 : margin;
		int baseZ = templateId.equals(CORNER) ? margin : 0;
		// Rotate the entire virtual 48x48 cell, including the template's offset.
		// Rotating/recentering each cropped bounding box separately shifts the
		// ports, especially at 90/180 degrees. The full cell uses the inclusive
		// maximum (47), keeping every orientation in this cell's own chunks.
		BlockPos rotated = StructureTemplate.transform(new BlockPos(baseX, 0, baseZ), Mirror.NONE, rotation, BlockPos.ZERO);
		int max = SUBSECTOR_SIZE - 1;
		int shiftX = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? max : 0;
		int shiftZ = rotation == Rotation.COUNTERCLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? max : 0;
		return rotated.offset(cellX + shiftX, y, cellZ + shiftZ);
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
