package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Fits authored supports to the actual underside of each module, never its neighbours. */
final class NetherMegaSupports {
	static final ResourceLocation EDGE = id("pillars_1");
	static final ResourceLocation INTERIOR = id("pillars_2");
	private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
	// Weak keys release derived geometry when the world's template manager is discarded.
	private static final Map<StructureTemplate, Map<CacheKey, StructureTemplate>> CACHE = new WeakHashMap<>();

	private NetherMegaSupports() {}

	static ResourceLocation selectTemplate(long seed, int sx, int sz, NetherMegaStructure.Layout layout, int x, int z) {
		if (!layout.active()[z][x] || layout.mask()[z][x] == 0) return null;
		if (adjacentToEmpty(seed, sx, sz, layout, x, z)) return EDGE;
		// One independent 50/50 decision per module, not per support or chunk.
		return (NetherMegaStructure.mix(seed ^ 0x50494C4C41525332L, sx * 3L + x, sz * 3L + z) & 1L) == 0 ? INTERIOR : null;
	}

	static boolean adjacentToEmpty(long seed, int sx, int sz, NetherMegaStructure.Layout layout, int x, int z) {
		for (Direction side : SIDES) {
			int nx = x + side.getStepX(), nz = z + side.getStepZ();
			NetherMegaStructure.Layout other = layout;
			if (nx < 0 || nx >= 3 || nz < 0 || nz >= 3) {
				int nsx = sx + Math.floorDiv(nx, 3), nsz = sz + Math.floorDiv(nz, 3);
				if (NetherMegaStructure.isEmptySector(seed, nsx, nsz)) return true;
				// Only occupancy matters here. Do not plan stairs in neighbouring sectors.
				other = NetherMegaStructure.createLayout(seed, nsx, nsz, 0);
				nx = Math.floorMod(nx, 3);
				nz = Math.floorMod(nz, 3);
			}
			if (!other.active()[nz][nx] || other.mask()[nz][nx] == 0) return true;
		}
		return false;
	}

	static StructureTemplate template(StructureTemplateManager manager, ResourceLocation supportId, Spec spec) {
		StructureTemplate module = manager.getOrCreate(NetherMegaStructure.templateForMask(spec.mask, spec.low != null));
		StructureTemplate support = manager.getOrCreate(supportId);
		synchronized (CACHE) {
			return CACHE.computeIfAbsent(module, ignored -> new HashMap<>())
				.computeIfAbsent(new CacheKey(support, spec), ignored -> buildTemplate(module, support, spec));
		}
	}

	static StructureTemplate buildTemplate(StructureTemplate module, StructureTemplate support, Spec spec) {
		ResourceLocation moduleId = NetherMegaStructure.templateForMask(spec.mask, spec.low != null);
		Rotation moduleRotation = NetherMegaStructure.rotationForMask(spec.mask, spec.low);
		BlockPos moduleOrigin = NetherMegaStructure.placementFor(moduleId, moduleRotation, 0, 0, spec.floorY);
		Map<BlockPos, Integer> underside = new HashMap<>();
		for (var block : solidBlocks(module)) {
			BlockPos p = transform(block.pos(), moduleRotation).offset(moduleOrigin);
			underside.merge(new BlockPos(p.getX(), 0, p.getZ()), p.getY(), Math::min);
		}
		List<StructureTemplate.StructureBlockInfo> source = solidBlocks(support);
		int top = support.getSize().getY() - 1;
		if (source.isEmpty() || top != 46) throw new IllegalStateException("Expected a nonempty 47-block support");
		Map<BlockPos, StructureTemplate.StructureBlockInfo> result = new LinkedHashMap<>();
		for (Station station : stations(spec.mask, support.getSize().getX(), support.getSize().getZ())) {
			int capY = Integer.MAX_VALUE;
			for (var block : source) if (block.pos().getY() == top) {
				BlockPos p = transform(block.pos().atY(0), station.rotation).offset(station.origin);
				Integer floor = underside.get(p);
				if (floor == null) throw new IllegalStateException("Support cap outside module floor at " + p + " / " + spec);
				capY = Math.min(capY, floor);
			}
			if (capY == Integer.MAX_VALUE) throw new IllegalStateException("Support has no cap");
			int bottomY = capY - top;
			if (bottomY < 0) throw new IllegalStateException("Support extends below the Nether build height");
			for (var block : source) {
				BlockPos p = transform(block.pos(), station.rotation).offset(station.origin).offset(0, bottomY, 0);
				BlockState state = block.state().rotate(station.rotation);
				put(result, p, state, block.nbt());
				// Upper-floor foundations reach bedrock too, using only the original
				// shaft footprints. No solid rectangular filler and no air excavation.
				if (block.pos().getY() == 0) for (int y = 0; y < bottomY; y++) put(result, p.atY(y), state, null);
				// The cap embeds in the bottom floor layer. On stairs, extend it only
				// as far as that column's real underside, never through the walking surface.
				if (block.pos().getY() == top) {
					int floor = underside.get(p.atY(0));
					for (int y = p.getY() + 1; y <= floor; y++) put(result, p.atY(y), state, null);
				}
			}
		}
		return encode(result.values().stream().toList(), spec.floorY + (spec.low == null ? 1 : 13));
	}

	/** One footprint per exit: two for a bridge/L, three for T, four for cross. */
	static List<Station> stations(int mask, int width, int length) {
		List<Station> result = new ArrayList<>();
		if (width > 24 || length > 18) throw new IllegalArgumentException("Support exceeds the authored exit bay");
		for (int index = 0; index < SIDES.length; index++) {
			if ((mask & (1 << index)) == 0) continue;
			Rotation rotation = switch (index) {
				case 0 -> Rotation.NONE;
				case 1 -> Rotation.CLOCKWISE_90;
				case 2 -> Rotation.CLOCKWISE_180;
				default -> Rotation.COUNTERCLOCKWISE_90;
			};
			BlockPos base = new BlockPos((48 - width) / 2, 0, (18 - length) / 2);
			BlockPos origin = transform(base, rotation).offset(
				rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? 47 : 0, 0,
				rotation == Rotation.COUNTERCLOCKWISE_90 || rotation == Rotation.CLOCKWISE_180 ? 47 : 0);
			result.add(new Station(origin, rotation));
		}
		return result;
	}

	static List<StructureTemplate.StructureBlockInfo> solidBlocks(StructureTemplate template) {
		CompoundTag data = template.save(new CompoundTag());
		ListTag palette = data.getList("palette", 10);
		if (palette.isEmpty()) throw new IllegalArgumentException("Supports require a single, nonempty template palette");
		List<BlockState> states = new ArrayList<>();
		for (int i = 0; i < palette.size(); i++) states.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(i)));
		List<StructureTemplate.StructureBlockInfo> result = new ArrayList<>();
		ListTag blocks = data.getList("blocks", 10);
		for (int i = 0; i < blocks.size(); i++) {
			CompoundTag block = blocks.getCompound(i);
			BlockState state = states.get(block.getInt("state"));
			if (state.isAir() || state.is(Blocks.STRUCTURE_VOID) || state.is(Blocks.STRUCTURE_BLOCK)) continue;
			ListTag pos = block.getList("pos", 3);
			result.add(new StructureTemplate.StructureBlockInfo(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)),
				state, block.contains("nbt", 10) ? block.getCompound("nbt").copy() : null));
		}
		return result;
	}

	private static void put(Map<BlockPos, StructureTemplate.StructureBlockInfo> blocks, BlockPos pos, BlockState state, CompoundTag nbt) {
		blocks.put(pos, new StructureTemplate.StructureBlockInfo(pos, state, nbt));
	}

	private static StructureTemplate encode(List<StructureTemplate.StructureBlockInfo> blocks, int height) {
		CompoundTag data = new CompoundTag();
		data.put("size", ints(48, height, 48));
		data.put("entities", new ListTag());
		Map<BlockState, Integer> indices = new LinkedHashMap<>();
		ListTag entries = new ListTag();
		for (var block : blocks) {
			CompoundTag entry = new CompoundTag();
			entry.put("pos", ints(block.pos().getX(), block.pos().getY(), block.pos().getZ()));
			entry.putInt("state", indices.computeIfAbsent(block.state(), ignored -> indices.size()));
			if (block.nbt() != null) entry.put("nbt", block.nbt().copy());
			entries.add(entry);
		}
		ListTag palette = new ListTag();
		indices.keySet().forEach(state -> palette.add(NbtUtils.writeBlockState(state)));
		data.put("palette", palette);
		data.put("blocks", entries);
		StructureTemplate result = new StructureTemplate();
		result.load(BuiltInRegistries.BLOCK.asLookup(), data);
		return result;
	}

	private static ListTag ints(int... values) {
		ListTag result = new ListTag();
		for (int value : values) result.add(IntTag.valueOf(value));
		return result;
	}

	private static BlockPos transform(BlockPos pos, Rotation rotation) {
		return StructureTemplate.transform(pos, Mirror.NONE, rotation, BlockPos.ZERO);
	}

	private static ResourceLocation id(String name) {
		return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/test_structure/" + name);
	}

	record Station(BlockPos origin, Rotation rotation) {}
	private record CacheKey(StructureTemplate support, Spec spec) {}
	record Spec(int mask, Direction low, int floorY) {
		CompoundTag save() {
			CompoundTag tag = new CompoundTag();
			tag.putInt("Mask", mask);
			tag.putInt("FloorY", floorY);
			if (low != null) tag.putString("Low", low.getName());
			return tag;
		}

		static Spec load(CompoundTag tag) {
			return new Spec(tag.getInt("Mask"), tag.contains("Low") ? Direction.byName(tag.getString("Low")) : null, tag.getInt("FloorY"));
		}
	}
}
