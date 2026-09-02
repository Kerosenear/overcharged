package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;

/** Bakes the authored architecture into a cell, including its actual port origin.
 * No source NBT is overwritten; decorated block states rotate with the geometry. */
final class NetherMegaArchitectureGeometry {
	private record Key(String module, int mask, Direction stairLow, int window, StructureTemplate designs) {}
	private static final Map<StructureTemplate, Map<Key, StructureTemplate>> CACHE = new WeakHashMap<>();
	static StructureTemplate template(StructureTemplate source, NetherMegaArchitecture.Spec spec) {
		return template(source, spec, source);
	}
	static StructureTemplate template(StructureTemplate source, NetherMegaArchitecture.Spec spec, StructureTemplate designs) {
		// Alley foliage is seeded per placed module; do not retain an unbounded
		// per-coordinate collection of derived templates in the source cache.
		if (spec.variant().equals("alley")) return build(source, spec, designs);
		// Do not retain a WeakHashMap source key through its own cache value.
		Key key = new Key(spec.module(), spec.mask(), spec.stairLow(),spec.variant().equals("closed_1") ? spec.window() : -1,
			spec.variant().equals("closed_1") && designs != source ? designs : null);
		synchronized (CACHE) { return CACHE.computeIfAbsent(source, ignored -> new HashMap<>()).computeIfAbsent(key, ignored -> build(source, spec, designs)); }
	}
	private static StructureTemplate build(StructureTemplate source, NetherMegaArchitecture.Spec spec, StructureTemplate designs) {
		Map<BlockPos, StructureBlockInfo> raw = new LinkedHashMap<>();
		for (var b : NetherMegaSupports.solidBlocks(source)) raw.put(b.pos(), b);
		if (spec.module().endsWith("_extra_small")) return buildNarrow(source, spec, raw);
		Map<BlockPos, StructureBlockInfo> fitted = new LinkedHashMap<>();
		Rotation rotation = Rotation.NONE; // Fit first, decorate fitted facades, then rotate once.
		if (spec.module().equals("dead_end_small")) {
			// Authored opening is SOUTH, closed end is z=0. Reverse, then fit the
			// rail to the current 24-block floor; the end wall sits just beyond it.
			int length = source.getSize().getZ();
			for (int z = 0; z <= 24; z++) {
				int sourceZ = length - 1 - z * (length - 1) / 24;
				for (var b : raw.values()) if (b.pos().getZ() == sourceZ) {
					// Reflection must also reverse directional state on this prototype.
					var state = b.state().mirror(Mirror.LEFT_RIGHT);
					put(fitted, new BlockPos(b.pos().getX() + (48 - source.getSize().getX()) / 2, b.pos().getY(), z), state, b, rotation);
				}
			}
		} else for (var b : raw.values()) {
			BlockPos p = b.pos();
			if (spec.module().equals("bridge_small") || spec.module().equals("stairs_small")) p = p.offset((48 - source.getSize().getX()) / 2, 0, 0);
			else if (spec.module().equals("corner_small")) {
				if (source.getSize().getX() == 29 && source.getSize().getZ() == 29)
					p = new BlockPos(cornerAxis(p.getX()), p.getY(), cornerAxis(p.getZ()));
				else if (source.getSize().getX() != 28 || source.getSize().getZ() != 28)
					throw new IllegalArgumentException("Expected authored 28/29-square architecture corner");
			} else if (!spec.module().equals("crossroads_small") && !spec.module().equals("three_way_crossroads_small")) {
				throw new IllegalArgumentException("Register an architecture geometry adapter for " + spec.module());
			}
			put(fitted, p, b.state(), b, rotation);
		}
		if (spec.module().equals("dead_end_small")) {
			// The cropped open_1/ribcage entrance lost its lowest post block.
			// Restore only the entry feet, without filling the authored rail gaps.
			for (int x : new int[]{20, 27}) for (int z = 0; z < 2; z++) {
				BlockPos foot = new BlockPos(x, 0, z); var above = fitted.get(foot.above());
				if (!fitted.containsKey(foot) && above != null && above.state().is(net.minecraft.world.level.block.Blocks.NETHER_BRICKS))
					fitted.put(foot, new StructureBlockInfo(foot, above.state(), null));
			}
		}
		if (spec.variant().equals("closed_1")) NetherMegaWindows.applyToModule(fitted, spec.module(), spec.window(), designs);
		if (spec.variant().equals("alley")) decorateAlley(fitted, spec, source.getSize().getY());
		Map<BlockPos, StructureBlockInfo> rotated = new LinkedHashMap<>();
		Rotation cellRotation = NetherMegaStructure.rotationForMask(spec.mask(),spec.stairLow());
		for (var b : fitted.values()) put(rotated, b.pos(), b.state(), b, cellRotation);
		return NetherMegaSupports.encode(List.copyOf(rotated.values()), source.getSize().getY());
	}

	/** Extra-small architecture is authored around the final two-wide floor.
	 * Its four-wide shell sits one block outside either walking lane. */
	private static StructureTemplate buildNarrow(StructureTemplate source, NetherMegaArchitecture.Spec spec,
		Map<BlockPos, StructureBlockInfo> raw) {
		int x = 0, z = 0;
		if (spec.module().equals("bridge_extra_small") || spec.module().equals("dead_end_extra_small")) x = 22;
		else if (spec.module().equals("corner_extra_small")) { x = 0; z = 0; }
		else if (!spec.module().equals("crossroads_extra_small") && !spec.module().equals("three_way_crossroads_extra_small"))
			throw new IllegalArgumentException("Register a narrow architecture adapter for " + spec.module());
		Rotation rotation = NetherMegaStructure.rotationForMask(spec.mask(), null);
		Map<BlockPos, StructureBlockInfo> result = new LinkedHashMap<>();
		for (var block : raw.values()) {
			BlockPos authored = spec.module().equals("dead_end_extra_small")
				? new BlockPos(block.pos().getX(), block.pos().getY(), source.getSize().getZ() - 1 - block.pos().getZ()) : block.pos();
			var state = spec.module().equals("dead_end_extra_small") ? block.state().mirror(Mirror.LEFT_RIGHT) : block.state();
			BlockPos canonical = authored.offset(x, 0, z);
			if (canonical.getX() < 0 || canonical.getX() >= 48 || canonical.getZ() < 0 || canonical.getZ() >= 48) continue;
			put(result, canonical, state, block, rotation);
		}
		if (result.isEmpty()) throw new IllegalArgumentException("Empty extra-small architecture " + spec.module());
		return NetherMegaSupports.encode(List.copyOf(result.values()), source.getSize().getY());
	}

	/** Each authored wart canopy is one tree. Independently, half the trees gain
	 * one adjacent wart block in a deterministic free six-direction position. */
	private static void decorateAlley(Map<BlockPos, StructureBlockInfo> blocks, NetherMegaArchitecture.Spec spec, int height) {
		Set<BlockPos> wart = new HashSet<>();
		for (var b : blocks.values()) if (b.state().is(net.minecraft.world.level.block.Blocks.NETHER_WART_BLOCK)) wart.add(b.pos());
		Set<BlockPos> unseen = new HashSet<>(wart);
		while (!unseen.isEmpty()) {
			BlockPos root = unseen.stream().min(Comparator.comparingLong(BlockPos::asLong)).orElseThrow();
			List<BlockPos> tree = new ArrayList<>(); ArrayDeque<BlockPos> queue = new ArrayDeque<>();
			queue.add(root); unseen.remove(root);
			while (!queue.isEmpty()) {
				BlockPos p = queue.remove(); tree.add(p);
				for (var direction : net.minecraft.core.Direction.values()) {
					BlockPos n = p.relative(direction);
					if (unseen.remove(n)) queue.add(n);
				}
			}
			Random random = new Random(NetherMegaStructure.mix(spec.decorationSeed() ^ 0x414C4C45595F5754L,
				root.getX() ^ root.getY() << 16, root.getZ()));
			if (!random.nextBoolean()) continue;
			Set<BlockPos> candidates = new HashSet<>();
			for (BlockPos p : tree) for (var direction : net.minecraft.core.Direction.values()) {
				BlockPos n = p.relative(direction);
				if (n.getX() < 0 || n.getX() >= 48 || n.getY() < 0 || n.getY() >= height || n.getZ() < 0 || n.getZ() >= 48 || wart.contains(n)) continue;
				var occupied = blocks.get(n); if (occupied == null || occupied.state().isAir()) candidates.add(n);
			}
			if (candidates.isEmpty()) continue;
			List<BlockPos> choices = new ArrayList<>(candidates); choices.sort(Comparator.comparingLong(BlockPos::asLong));
			BlockPos extra = choices.get(random.nextInt(choices.size()));
			blocks.put(extra, new StructureBlockInfo(extra, net.minecraft.world.level.block.Blocks.NETHER_WART_BLOCK.defaultBlockState(), null));
		}
	}
	private static int cornerAxis(int v) { return v < 21 ? v * 20 / 21 : v - 1; }
	private static void put(Map<BlockPos, StructureBlockInfo> result, BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
		StructureBlockInfo source, Rotation rotation) {
		BlockPos target = NetherMegaStructure.rotateCellOrigin(pos, rotation);
		if (target.getX() < 0 || target.getX() >= 48 || target.getZ() < 0 || target.getZ() >= 48) throw new IllegalStateException("Architecture outside its 48-block cell");
		result.put(target, new StructureBlockInfo(target, state.rotate(rotation), source.nbt()));
	}
}
