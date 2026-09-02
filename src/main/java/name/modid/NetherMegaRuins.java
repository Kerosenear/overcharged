package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.*;

/** One continuous world-space erosion field shared by floors and architecture. */
final class NetherMegaRuins {
	enum Layer { LAYOUT, ARCHITECTURE, ASSEMBLY }
	private static final int SEAM_DEPTH = 3;
	private NetherMegaRuins() {}

	static double level(long seed, int cellX, int cellZ) {
		return .20 + .80 * unit(NetherMegaStructure.mix(seed ^ 0x5255494E4C455645L, cellX, cellZ));
	}

	static StructureTemplate template(StructureTemplate source, NetherMegaArchitecture.Spec spec, Layer layer) {
		return template(source, spec, layer, Set.of());
	}
	static StructureTemplate template(StructureTemplate source, NetherMegaArchitecture.Spec spec, Layer layer, Set<BlockPos> extraContacts) {
		if (spec == null || !spec.ruined()) return source;
		var size = source.getSize();
		List<StructureTemplate.StructureBlockInfo> blocks = NetherMegaSupports.blocks(source, true);
		List<StructureTemplate.StructureBlockInfo> solids = blocks.stream().filter(b -> !b.state().isAir()).toList();
		if (solids.size() < 12) return source;

		Set<BlockPos> support = new HashSet<>(layer != Layer.ARCHITECTURE ? supportFootprint(spec) : Set.of());
		support.addAll(extraContacts);
		Set<BlockPos> contactCuts = layer == Layer.ASSEMBLY ? contactCuts(spec, support) : Set.of();
		Set<BlockPos> survivingContacts = new HashSet<>(support); survivingContacts.removeAll(contactCuts);
		List<Candidate> candidates = new ArrayList<>();
		for (var block : solids) {
			BlockPos cell = cellPosition(block.pos(), spec, layer);
			if (layer == Layer.ASSEMBLY && cell.getY() < 2 && support.contains(cell.atY(0))) continue; // joint cut handled once below
			if (protectedSeam(cell, spec.ruinedNeighbours()) || layer != Layer.ASSEMBLY && support.contains(cell.atY(0))) continue;
			double severity = blendedLevel(spec, cell);
			int worldX = seamCoordinate(spec.cellX(), cell.getX(), spec.ruinedNeighbours(), 8, 2);
			int worldZ = seamCoordinate(spec.cellZ(), cell.getZ(), spec.ruinedNeighbours(), 1, 4);
			int stackY = cell.getY() + (layer == Layer.ARCHITECTURE && !spec.module().endsWith("_extra_small") ? 1 : 0);
			double score = damageScore(spec.ruinSeed(), worldX, stackY, worldZ, severity);
			candidates.add(new Candidate(block, score, score > 0));
		}

		// Evaluate the final collapse, not just the initial cut, against the budget.
		// A small cut must not cascade into deleting a whole annex/module.
		long floors = solids.stream().filter(b -> b.pos().getY() < 2).count();
		for (int attempt = 0; attempt < 10; attempt++) {
			Set<BlockPos> removed = new HashSet<>();
			for (var b : solids) if (b.pos().getY() < 2 && contactCuts.contains(b.pos().atY(0))) removed.add(b.pos());
			for (Candidate c : candidates) {
				BlockPos p = cellPosition(c.block().pos(), spec, layer);
				int edgeDistance = Math.min(Math.min(p.getX(), 47 - p.getX()), Math.min(p.getZ(), 47 - p.getZ()));
				// The shared face is immutable across budget retries: neighbours
				// must not choose different cuts because their interior masses differ.
				if (c.field() > attempt * .025 * Math.min(1, edgeDistance / 6.0)) removed.add(c.block().pos());
			}
			if (removed.isEmpty()) candidates.stream().filter(c -> {
				BlockPos p = cellPosition(c.block().pos(), spec, layer);
				return p.getX() > 2 && p.getX() < 45 && p.getZ() > 2 && p.getZ() < 45;
			}).max(Comparator.comparingDouble(Candidate::field)).ifPresent(c -> removed.add(c.block().pos()));
			if (spec.set().equals("alley")) NetherMegaTrees.expandDamage(solids, removed);
			if (layer == Layer.ASSEMBLY) {
				int before;
				do {
					before = removed.size(); removeFloating(solids, removed, spec, survivingContacts);
					if (spec.set().equals("alley")) NetherMegaTrees.expandDamage(solids, removed);
				} while (removed.size() != before);
			}
			if (removed.size() > solids.size() * .32 || layer == Layer.ASSEMBLY && floors > 0 && removed.stream().filter(p -> p.getY() < 2).count() > floors * .32) continue;
			return NetherMegaSupports.encode(blocks.stream().filter(b -> !removed.contains(b.pos())).toList(), size.getX(), size.getY(), size.getZ());
		}
		return source; // Structural safety wins over forcing damage on a fragile piece.
	}
	/** A shared, bounded cut through the capital and both floor layers. Keeping
	 * part of the contact is structural restraint, not an indestructible cuboid. */
	static Set<BlockPos> contactCuts(NetherMegaArchitecture.Spec spec, Set<BlockPos> contacts) {
		if (!spec.ruined() || contacts.isEmpty()) return Set.of();
		List<BlockPos> ranked = new ArrayList<>(contacts);
		ranked.removeIf(p -> protectedSeam(p, spec.ruinedNeighbours()));
		ranked.sort(Comparator.<BlockPos>comparingDouble(p -> damageScore(spec.ruinSeed(), spec.cellX() * 48 + p.getX(), 0,
			spec.cellZ() * 48 + p.getZ(), spec.ruinLevel())).reversed().thenComparingLong(BlockPos::asLong));
		int limit = Math.max(1, contacts.size() / 4); Set<BlockPos> result = new HashSet<>();
		Set<BlockPos> remaining = new HashSet<>(contacts);
		for (BlockPos p : ranked) {
			if (result.size() >= limit) break;
			if (!result.isEmpty() && damageScore(spec.ruinSeed(), spec.cellX() * 48 + p.getX(), 0, spec.cellZ() * 48 + p.getZ(), spec.ruinLevel()) <= 0) break;
			if (Arrays.stream(NetherMegaPlanner.SIDES).map(p::relative).filter(contacts::contains).count() > 2) continue;
			List<BlockPos> neighbours = Arrays.stream(NetherMegaPlanner.SIDES).map(p::relative).filter(remaining::contains).toList();
			// Chip the rim inward, never punch out the core of a load-bearing shaft
			// or split its remaining contact into isolated pieces.
			if (neighbours.isEmpty() || neighbours.size() > 2) continue;
			remaining.remove(p);
			Set<BlockPos> connected = new HashSet<>(); ArrayDeque<BlockPos> q = new ArrayDeque<>(); q.add(neighbours.get(0));
			while (!q.isEmpty()) { BlockPos n = q.remove(); if (!connected.add(n)) continue;
				for (var d : NetherMegaPlanner.SIDES) if (remaining.contains(n.relative(d)) && !connected.contains(n.relative(d))) q.add(n.relative(d)); }
			if (!connected.containsAll(neighbours)) { remaining.add(p); continue; }
			result.add(p);
		}
		return result;
	}
	private static double damageScore(long seed, int x, int y, int z, double severity) {
		double broad = field(seed, x, y, z) - (.69 - .12 * severity);
		double small = valueNoise(seed ^ 0x43484950535F534DL, x, y, z, 3) - (.85 - .09 * severity);
		double pinhole = random(seed ^ 0x50494E484F4C4553L, x, y, z) - (.997 - .009 * severity);
		return Math.max(broad, Math.max(small, pinhole));
	}
	/** Same world-space damage field below the floor. The shared contact cut
	 * erodes capitals and flooring together; surviving capital fragments stay rooted. */
	static StructureTemplate foundation(StructureTemplate source, NetherMegaArchitecture.Spec spec, int floorY) {
		if (spec == null || !spec.ruined()) return source;
		var blocks = NetherMegaSupports.solidBlocks(source); Set<BlockPos> original = new HashSet<>(), caps = new HashSet<>();
		Set<BlockPos> contacts = new HashSet<>();
		for (var b : blocks) { original.add(b.pos()); if (b.pos().getY() == floorY - 1) contacts.add(b.pos().atY(0)); }
		Set<BlockPos> cuts = contactCuts(spec, contacts);
		for (var b : blocks) if (b.pos().getY() >= floorY - 3 && !cuts.contains(b.pos().atY(0))) caps.add(b.pos());
		for (int attempt = 0; attempt < 8; attempt++) {
			Set<BlockPos> keep = new HashSet<>(original);
			for (BlockPos p : original) {
				if (p.getY() >= floorY - 3 && cuts.contains(p.atY(0))) { keep.remove(p); continue; }
				if (p.getY() < 2 || caps.contains(p) || attempt == 7) continue;
				boolean surface = false; for (var d : net.minecraft.core.Direction.values()) if (!original.contains(p.relative(d))) surface = true;
				if (!surface) continue;
				double score = damageScore(spec.ruinSeed(), spec.cellX() * 48 + p.getX(), p.getY() - floorY, spec.cellZ() * 48 + p.getZ(), spec.ruinLevel());
				if (score > attempt * .035) keep.remove(p);
			}
			Set<BlockPos> grounded = new HashSet<>(); ArrayDeque<BlockPos> queue = new ArrayDeque<>();
			for (BlockPos p : keep) if (p.getY() == 0) queue.add(p);
			while (!queue.isEmpty()) { BlockPos p = queue.remove(); if (!grounded.add(p)) continue;
				for (var d : net.minecraft.core.Direction.values()) { BlockPos n = p.relative(d); if (keep.contains(n) && !grounded.contains(n)) queue.add(n); }
			}
			if (!grounded.containsAll(caps) || grounded.size() < original.size() * .75) continue;
			return NetherMegaSupports.encode(blocks.stream().filter(b -> grounded.contains(b.pos())).toList(), floorY);
		}
		return source;
	}

	/** Standard layouts are still rotated by StructurePlaceSettings; architecture
	 * and narrow layouts already have their rotation baked into a 48-square cell. */
	static BlockPos cellPosition(BlockPos source, NetherMegaArchitecture.Spec spec, Layer layer) {
		if (layer != Layer.LAYOUT || spec.module().endsWith("_extra_small")) return source;
		Rotation rotation = NetherMegaStructure.rotationForMask(spec.mask(),spec.stairLow());
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID,
			"nether_megastructure/layout/" + spec.module());
		BlockPos origin = NetherMegaStructure.placementFor(id, rotation, 0, 0, 0);
		return StructureTemplate.transform(source, Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
	}
	/** Flood the surviving combined floor/wall/room/decor graph from actual
	 * support contacts and open module seams. Interior islands severed on both
	 * sides have no anchor and collapse together, including their decoration.
	 * A component touching a shared seam may be carried by the neighbouring cell. */
	private static void removeFloating(List<StructureTemplate.StructureBlockInfo> source, Set<BlockPos> removed,
		NetherMegaArchitecture.Spec spec, Set<BlockPos> support) {
		Set<BlockPos> remaining = new HashSet<>(); ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		for (var b : source) if (!removed.contains(b.pos())) remaining.add(b.pos());
		for (BlockPos p : remaining) {
			boolean root = p.getY() < 2 && support.contains(p.atY(0));
			root |= p.getZ() == 0 && (spec.mask() & 1) != 0 || p.getX() == 47 && (spec.mask() & 2) != 0
				|| p.getZ() == 47 && (spec.mask() & 4) != 0 || p.getX() == 0 && (spec.mask() & 8) != 0;
			if (root) queue.add(p);
		}
		Set<BlockPos> grounded = new HashSet<>();
		while (!queue.isEmpty()) {
			BlockPos p = queue.remove(); if (!grounded.add(p)) continue;
			for (var d : net.minecraft.core.Direction.values()) { BlockPos n = p.relative(d); if (remaining.contains(n) && !grounded.contains(n)) queue.add(n); }
		}
		remaining.removeAll(grounded); removed.addAll(remaining);
	}

	private static boolean protectedSeam(BlockPos p, int ruinedNeighbours) {
		return p.getZ() < SEAM_DEPTH && (ruinedNeighbours & 1) == 0
			|| p.getX() >= 48 - SEAM_DEPTH && (ruinedNeighbours & 2) == 0
			|| p.getZ() >= 48 - SEAM_DEPTH && (ruinedNeighbours & 4) == 0
			|| p.getX() < SEAM_DEPTH && (ruinedNeighbours & 8) == 0;
	}

	/** Blend severity to the same midpoint on both faces. Ruined neighbours can
	 * share one continuous hole; intact neighbours retain a clean rim. */
	private static double blendedLevel(NetherMegaArchitecture.Spec spec, BlockPos p) {
		double value = spec.ruinLevel(); int mask = spec.ruinedNeighbours();
		if (p.getZ() < 6) value = blendEdge(value, neighbourLevel(spec, 0), p.getZ(), (mask & 1) != 0);
		if (p.getX() >= 42) value = blendEdge(value, neighbourLevel(spec, 1), 47 - p.getX(), (mask & 2) != 0);
		if (p.getZ() >= 42) value = blendEdge(value, neighbourLevel(spec, 2), 47 - p.getZ(), (mask & 4) != 0);
		if (p.getX() < 6) value = blendEdge(value, neighbourLevel(spec, 3), p.getX(), (mask & 8) != 0);
		return value;
	}
	/** The two outer block faces of adjacent ruined cells sample the same seam
	 * plane. Besides smooth noise, this makes their actual cut decision identical. */
	private static int seamCoordinate(int cell, int local, int neighbours, int negativeBit, int positiveBit) {
		if (local == 0 && (neighbours & negativeBit) != 0) return cell * 48;
		if (local == 47 && (neighbours & positiveBit) != 0) return (cell + 1) * 48;
		return cell * 48 + local;
	}
	private static double blendEdge(double own, double neighbour, double distance, boolean ruined) {
		double midpoint = ruined ? (own + neighbour) * .5 : own * .5;
		return midpoint + (own - midpoint) * Math.min(1, distance / 6.0);
	}
	private static double neighbourLevel(NetherMegaArchitecture.Spec spec, int side) {
		var direction = NetherMegaPlanner.SIDES[side];
		return level(spec.ruinSeed(), spec.cellX() + direction.getStepX(), spec.cellZ() + direction.getStepZ());
	}

	/** Current support-cap footprints, used to coordinate erosion on both sides
	 * of the capital/floor interface, not as invulnerable floor rectangles. */
	static Set<BlockPos> supportFootprint(NetherMegaArchitecture.Spec architecture) {
		String id = architecture.foundation(); if (id.isEmpty()) return Set.of();
		int width, depth; boolean narrow = false, dense7 = false;
		if (id.contains("pillars_3/")) { width = 5; depth = 5; }
		else if (id.contains("pillars_7/")) { width = 6; depth = 12; dense7 = true; }
		else if (id.contains("pillars_8/")) { width = 6; depth = 6; }
		else if (id.contains("pillars_9/")) { width = 4; depth = 1; narrow = true; }
		else return Set.of();
		var spec = narrow ? NetherMegaSupports.Spec.narrow(architecture.mask(), 46)
			: new NetherMegaSupports.Spec(architecture.mask(), null, 46, false, -1, false, dense7, false);
		Set<BlockPos> result = new HashSet<>();
		for (var station : NetherMegaSupports.foundationStations(spec, width, depth))
			for (int z = 0; z < depth; z++) for (int x = 0; x < width; x++) {
				BlockPos p = StructureTemplate.transform(new BlockPos(x, 0, z), Mirror.NONE, station.rotation(), BlockPos.ZERO)
					.offset(station.origin());
				result.add(p.atY(0));
			}
		return result;
	}

	private static double field(long seed, int x, int y, int z) {
		return valueNoise(seed ^ 0x5255494E4649454CL, x, y, z, 11) * .68
			+ valueNoise(seed ^ 0x5255494E4C415247L, x, y, z, 23) * .32;
	}
	private static double valueNoise(long seed, int x, int y, int z, int scale) {
		int x0 = Math.floorDiv(x, scale), y0 = Math.floorDiv(y, scale), z0 = Math.floorDiv(z, scale);
		double tx = smooth(Math.floorMod(x, scale) / (double) scale);
		double ty = smooth(Math.floorMod(y, scale) / (double) scale);
		double tz = smooth(Math.floorMod(z, scale) / (double) scale);
		double[] yz = new double[4]; int index = 0;
		for (int dz = 0; dz <= 1; dz++) for (int dy = 0; dy <= 1; dy++) {
			double a = random(seed, x0, y0 + dy, z0 + dz), b = random(seed, x0 + 1, y0 + dy, z0 + dz);
			yz[index++] = lerp(a, b, tx);
		}
		return lerp(lerp(yz[0], yz[1], ty), lerp(yz[2], yz[3], ty), tz);
	}
	private static double random(long seed, int x, int y, int z) {
		return unit(NetherMegaStructure.mix(seed ^ y * 0x9E3779B97F4A7C15L, x, z));
	}
	private static double smooth(double t) { return t * t * (3 - 2 * t); }
	private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
	private static double unit(long bits) { return (bits >>> 11) * 0x1.0p-53; }
	private record Candidate(StructureTemplate.StructureBlockInfo block, double field, boolean selected) {}
}
