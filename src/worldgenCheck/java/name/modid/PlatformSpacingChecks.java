package name.modid;

import java.util.*;
import static name.modid.NetherMegaPlanner.Cell;
import static name.modid.WorldGenerationChecks.*;

final class PlatformSpacingChecks {
	static void run() throws Exception {
		var config = BiomeChecks.config();
		int large = 0, small = 0, pairs = 0, solidPairs = 0, boundaryPairs = 0, bridgedDiagonals = 0;
		for (long seed : new long[]{1, -1, 42, Long.MIN_VALUE, Long.MAX_VALUE}) {
			var p = new NetherMegaPlanner(seed, config); var reverse = new NetherMegaPlanner(seed, config);
			Set<Cell> occupied = new HashSet<>(); Map<Cell, NetherMegaPlanner.Tile> snapshot = new LinkedHashMap<>();
			for (int z = -48; z <= 48; z++) for (int x = -48; x <= 48; x++) {
				var t = p.tile(x, z); snapshot.put(new Cell(x, z), t);
				if (t == null) continue;
				if (t.platform()) occupied.add(new Cell(x, z));
				for (var d : SIDES) if ((t.mask() & bit(d)) != 0) {
					var n = p.tile(x + d.getStepX(), z + d.getStepZ());
					expect(n != null && (n.mask() & bit(d.getOpposite())) != 0,
						"spacing broke connectivity at " + x + "," + z + " " + d + " biome=" + t.biome()
							+ " neighbour=" + (n == null ? "null" : n.biome() + "/" + n.mask()));
					expect(PlannerChecks.height(t, d) + (t.narrow() ? 0 : 1) == PlannerChecks.height(n, d.getOpposite()) + (n.narrow() ? 0 : 1), "spacing broke walking heights");
				}
			}
			var clusters = NetherMegaPlatformSpacing.clusters(seed, occupied);
			Set<Cell> floorPairMembers = new HashSet<>();
			for (Cell root : occupied) if (!floorPairMembers.contains(root)) {
				int floor = snapshot.get(root).floorY(); List<Cell> component = new ArrayList<>(); ArrayDeque<Cell> queue = new ArrayDeque<>();
				queue.add(root); floorPairMembers.add(root);
				while (!queue.isEmpty()) {
					Cell cell = queue.remove(); component.add(cell);
					for (var d : SIDES) { Cell next = cell.neighbour(d); var nextTile = snapshot.get(next);
						if (occupied.contains(next) && nextTile != null && nextTile.floorY() == floor && floorPairMembers.add(next)) queue.add(next);
					}
				}
				if (component.size() == 2 && component.stream().allMatch(c -> Math.abs(c.x()) < 48 && Math.abs(c.z()) < 48)) {
					solidPairs++;
					for (Cell c : component) {
						var f = p.foundation(c.x(), c.z()); Cell other = component.get(0).equals(c) ? component.get(1) : component.get(0); int mask = 0;
						for (var d : SIDES) if (c.neighbour(d).equals(other)) mask = bit(d);
						expect(f.template().equals(PlannerChecks.solidId(mask)) && f.solidMask() == mask, "two same-floor platforms must be facing solid dead ends");
						if (Math.floorDiv(c.x(), 3) != Math.floorDiv(other.x(), 3) || Math.floorDiv(c.z(), 3) != Math.floorDiv(other.z(), 3)) boundaryPairs++;
					}
				}
			}
			for (Cell cell : occupied) for (int dx : new int[]{-1, 1}) for (int dz : new int[]{-1, 1}) {
				Cell diagonal = new Cell(cell.x() + dx, cell.z() + dz); if (!occupied.contains(diagonal)) continue;
				boolean bridge = occupied.contains(new Cell(cell.x() + dx, cell.z())) || occupied.contains(new Cell(cell.x(), cell.z() + dz));
				expect(bridge, "unbridged diagonal platform contact " + cell + " / " + diagonal); bridgedDiagonals++;
			}
			for (int i = 0; i < clusters.size(); i++) {
				var a = clusters.get(i);
				// Floor-two planning may split one already-approved source cluster into
				// several elevated islands. Those are not independent platform starts,
				// so the start-spacing invariant is checked on untouched lower clusters.
				boolean aRaised = a.cells().stream().anyMatch(c -> snapshot.get(c).floorY() == 58);
				if (a.cells().size() <= 2) { small++; continue; }
				if (aRaised) continue;
				large++;
				for (int j = i + 1; j < clusters.size(); j++) {
					var b = clusters.get(j); if (b.cells().size() <= 2 || b.cells().stream().anyMatch(c -> snapshot.get(c).floorY() == 58)) continue;
					// Independent edge-to-edge radius oracle, including cross-region components.
					for (Cell c : a.cells()) for (Cell d : b.cells()) {
						int dx = Math.max(0, Math.abs(c.x() - d.x()) - 1), dz = Math.max(0, Math.abs(c.z() - d.z()) - 1);
						expect(dx * dx + dz * dz > 81, "large lower platform clusters within 3 sectors: " + c + " / " + d);
					}
					pairs++;
				}
			}
			var keys = new ArrayList<>(snapshot.keySet()); Collections.reverse(keys);
			for (Cell c : keys) expect(Objects.equals(snapshot.get(c), reverse.tile(c.x(), c.z())), "spacing load-order dependence");
			for (int i = 100; i < 180; i++) reverse.tile(i * 24, -i * 24);
			expect(Objects.equals(snapshot.get(new Cell(0, 0)), reverse.tile(0, 0)), "spacing cache eviction");
		}
		expect(large > 20 && small > large, "spacing coverage");
		expect(solidPairs > 50 && boundaryPairs > 10 && bridgedDiagonals > 100, "solid-pair/diagonal coverage");
		System.out.println("PASS: " + solidPairs + " guaranteed solid pairs, " + boundaryPairs + " cross-sector members.");
		System.out.println("PASS: platform spacing, " + large + " large / " + small + " small components, " + pairs + " large-cluster pairs, "
			+ bridgedDiagonals / 2 + " bridged diagonal contacts; five seeds, seams, negative coordinates, reversed order and eviction.");
	}
}
