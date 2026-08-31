package name.modid;

import java.util.*;
import java.util.function.Function;
import static name.modid.NetherMegaPlanner.Cell;

/** Bounded priority thinning of complete candidate clusters, before stairs or
 * solid masks. No recursive final-layout queries and no chunk-order dependence. */
final class NetherMegaPlatformSpacing {
	record Cluster(Cell id, long priority, List<Cell> cells, int minX, int minZ, int maxX, int maxZ) {}
	static List<Cluster> clusters(long seed, Set<Cell> cells) {
		Set<Cell> unseen = new HashSet<>(cells); List<Cluster> result = new ArrayList<>();
		var ordered = cells.stream().sorted(Comparator.comparingInt(Cell::z).thenComparingInt(Cell::x)).toList();
		for (Cell root : ordered) {
			if (!unseen.remove(root)) continue;
			List<Cell> component = new ArrayList<>(); ArrayDeque<Cell> queue = new ArrayDeque<>(); queue.add(root);
			int minX = root.x(), minZ = root.z(), maxX = minX, maxZ = minZ;
			while (!queue.isEmpty()) {
				Cell c = queue.removeFirst(); component.add(c);
				minX = Math.min(minX, c.x()); minZ = Math.min(minZ, c.z()); maxX = Math.max(maxX, c.x()); maxZ = Math.max(maxZ, c.z());
				for (var d : NetherMegaPlanner.SIDES) { Cell n = c.neighbour(d); if (unseen.remove(n)) queue.add(n); }
			}
			result.add(new Cluster(root, NetherMegaStructure.mix(seed ^ 0x5350414345434C55L, root.x(), root.z()), List.copyOf(component), minX, minZ, maxX, maxZ));
		}
		return List.copyOf(result);
	}
	private final long seed;
	private final int span, radius, smallLimit;
	private final Function<Cell, List<Cluster>> source;
	private final Map<Cell, List<Cell>> proposals = new HashMap<>();
	private final Map<Cell, Set<Cell>> selections = new LinkedHashMap<>(16, .75f, true);
	NetherMegaPlatformSpacing(long seed, int span, NetherMegaConfig.Platforms config, Function<Cell, List<Cluster>> source) {
		this.seed = seed; this.span = span; radius = config.clusterSeparationSectors() * 3; smallLimit = config.nearbyClusterMaxModules(); this.source = source;
	}
	Set<Cell> select(Cell region) {
		Set<Cell> cached = selections.get(region); if (cached != null) return cached;
		Set<Cell> previous = null, result = Set.of();
		// Most conflicts settle in a two-cell halo. Expand only when the central
		// answer still changes, retaining a wide deterministic fallback for rare
		// diagonal-removal chains.
		for (int halo : new int[]{2, 4, 8, 16, 32, 64}) {
			result = select(region, halo);
			if (result.equals(previous)) break;
			previous = result;
		}
		result = Set.copyOf(result);
		if (selections.size() >= 128) selections.remove(selections.keySet().iterator().next());
		selections.put(region, result); return result;
	}
	private Set<Cell> select(Cell region, int halo) {
		// Resolve spacing first in a halo around the requested region. Diagonal
		// cleanup is deliberately done afterwards: a cell that looked like a
		// bridge in the raw seeds may itself have been removed by spacing.
		int minX = region.x() * span, minZ = region.z() * span, maxX = minX + span - 1, maxZ = minZ + span - 1;
		Map<Cell, Long> priorities = new HashMap<>();
		for (int rz = Math.floorDiv(minZ - halo, span); rz <= Math.floorDiv(maxZ + halo, span); rz++)
			for (int rx = Math.floorDiv(minX - halo, span); rx <= Math.floorDiv(maxX + halo, span); rx++)
				for (Cluster cluster : source.apply(new Cell(rx, rz))) {
					List<Cell> candidate = radius == 0 ? cluster.cells : proposal(cluster);
					if (!passesSpacing(cluster, candidate)) continue;
					for (Cell cell : candidate) priorities.put(cell, NetherMegaStructure.mix(seed ^ cluster.priority, cell.x(), cell.z()));
				}
		Set<Cell> kept = new HashSet<>(priorities.keySet());
		while (true) {
			Set<Cell> removed = new HashSet<>();
			for (Cell cell : kept) for (int dx : new int[]{-1, 1}) for (int dz : new int[]{-1, 1}) {
				Cell diagonal = new Cell(cell.x() + dx, cell.z() + dz);
				if (!kept.contains(diagonal) || kept.contains(new Cell(cell.x() + dx, cell.z())) || kept.contains(new Cell(cell.x(), cell.z() + dz))) continue;
				long a = priorities.get(cell), b = priorities.get(diagonal);
				Cell loser = Long.compareUnsigned(a, b) < 0 || a == b && before(cell, diagonal) ? diagonal : cell;
				removed.add(loser);
			}
			if (removed.isEmpty()) break;
			kept.removeAll(removed);
		}
		kept.removeIf(cell -> cell.x() < minX || cell.x() > maxX || cell.z() < minZ || cell.z() > maxZ);
		return kept;
	}
	private boolean passesSpacing(Cluster cluster, List<Cell> candidate) {
		if (radius == 0 || candidate.size() > smallLimit) return true;
		for (Cluster other : nearby(cluster, 1)) {
			if (other.id.equals(cluster.id)) continue;
			List<Cell> proposal = proposal(other);
			if ((proposal.size() > smallLimit || before(other, cluster)) && touches(candidate, proposal)) return false;
		}
		return true;
	}
	private List<Cell> proposal(Cluster c) {
		return proposals.computeIfAbsent(c.id, ignored -> {
			if (c.cells.size() <= smallLimit) return c.cells;
			for (Cluster n : nearby(c, radius + 1)) {
				if (n.cells.size() > smallLimit && before(n, c) && within(c, n, radius))
					return c.cells.subList(0, smallLimit); // BFS prefix stays connected.
			}
			return c.cells;
		});
	}
	private List<Cluster> nearby(Cluster c, int reach) {
		List<Cluster> result = new ArrayList<>();
		for (int z = Math.floorDiv(c.minZ - reach, span); z <= Math.floorDiv(c.maxZ + reach, span); z++)
			for (int x = Math.floorDiv(c.minX - reach, span); x <= Math.floorDiv(c.maxX + reach, span); x++) result.addAll(source.apply(new Cell(x, z)));
		return result;
	}
	private static boolean before(Cluster a, Cluster b) {
		int comparison = Long.compareUnsigned(a.priority, b.priority);
		return comparison < 0 || comparison == 0 && (a.id.z() < b.id.z() || a.id.z() == b.id.z() && a.id.x() < b.id.x());
	}
	private static boolean before(Cell a, Cell b) { return a.z() < b.z() || a.z() == b.z() && a.x() < b.x(); }
	/** Euclidean distance between occupied 48-block cell footprints, not roots.
 * Subtract one cell to measure edge-to-edge; diagonals use the same radius. */
	static boolean within(Cluster a, Cluster b, int radiusCells) {
		int dx = Math.max(0, Math.max(a.minX - b.maxX, b.minX - a.maxX) - 1);
		int dz = Math.max(0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ) - 1);
		if (dx * dx + dz * dz > radiusCells * radiusCells) return false;
		for (Cell p : a.cells) for (Cell q : b.cells) {
			dx = Math.max(0, Math.abs(p.x() - q.x()) - 1); dz = Math.max(0, Math.abs(p.z() - q.z()) - 1);
			if (dx * dx + dz * dz <= radiusCells * radiusCells) return true;
		}
		return false;
	}
	private static boolean touches(List<Cell> a, List<Cell> b) {
		for (Cell p : a) for (Cell q : b) if (Math.abs(p.x() - q.x()) + Math.abs(p.z() - q.z()) <= 1) return true;
		return false;
	}
}
