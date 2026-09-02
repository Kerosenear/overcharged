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
	private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
	// Weak keys release derived geometry when the world's template manager is discarded.
	private static final Map<StructureTemplate, Map<CacheKey, StructureTemplate>> CACHE = new WeakHashMap<>();

	private NetherMegaSupports() {}

	static StructureTemplate template(StructureTemplateManager manager, ResourceLocation supportId, Spec spec) {
		StructureTemplate module = manager.getOrCreate(spec.module());
		StructureTemplate support = manager.getOrCreate(supportId);
		if (spec.platform && spec.solidMask > 0 && supportId.equals(NetherMegaSolids.FULL))
			support = NetherMegaSolids.template(support, manager.getOrCreate(NetherMegaSolids.pattern(spec.solidPattern())), spec.solidMask);
		StructureTemplate resolvedSupport = support;
		// Full platforms have identical geometry regardless of the corridor mask
		// they replaced. Avoid caching 15 copies of every ~100k-block solid.
		Spec geometry = spec.platform ? new Spec(15, null, spec.floorY, true, spec.solidMask, false, false) : spec;
		synchronized (CACHE) {
			return CACHE.computeIfAbsent(module, ignored -> new HashMap<>())
				.computeIfAbsent(new CacheKey(resolvedSupport, geometry), ignored -> buildTemplate(module, resolvedSupport, geometry));
		}
	}

	static StructureTemplate buildTemplate(StructureTemplate module, StructureTemplate support, Spec spec) {
		if (!spec.legacy) return buildCurrentTemplate(module, support, spec);
		ResourceLocation moduleId = spec.module();
		Rotation moduleRotation = NetherMegaStructure.legacyRotationForMask(spec.mask, spec.low);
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

	private static StructureTemplate buildCurrentTemplate(StructureTemplate module, StructureTemplate support, Spec spec) {
		int padding = spec.platform && spec.solidMask > 0 && support.getSize().getX()>48 ? (support.getSize().getX()-48)/2 : 0;
		if (spec.narrow) module = NetherMegaNarrowLayouts.template(module, spec.mask);
		Rotation moduleRotation = spec.platform || spec.narrow ? Rotation.NONE : NetherMegaStructure.rotationForMask(spec.mask, spec.low);
		BlockPos moduleOrigin = spec.narrow ? new BlockPos(0, spec.floorY, 0) : NetherMegaStructure.placementFor(spec.module(), moduleRotation, 0, 0, spec.floorY);
		Map<BlockPos, Integer> underside = new HashMap<>();
		for (var block : solidBlocks(module)) {
			BlockPos p = transform(block.pos(), moduleRotation).offset(moduleOrigin);
			underside.merge(p.atY(0), p.getY(), Math::min);
		}
		List<StructureTemplate.StructureBlockInfo> source = solidBlocks(support);
		// A raised facade is taller than the core; do not push the whole base
		// down to make the ornament's top touch the platform.
		int top = padding>0 ? 46 : support.getSize().getY() - 1;
		if (source.isEmpty() || top < 0) throw new IllegalStateException("Empty foundation template");
		Map<BlockPos, StructureTemplate.StructureBlockInfo> result = new LinkedHashMap<>();
		for (Station station : foundationStations(spec, support.getSize().getX(), support.getSize().getZ())) {
			int capY = Integer.MAX_VALUE;
			for (var block : source) if (block.pos().getY() == top) {
				BlockPos p = transform(block.pos().atY(0), station.rotation).offset(station.origin);
				Integer floor = underside.get(p);
				if (floor != null) capY = Math.min(capY, floor - 1);
			}
			if (capY == Integer.MAX_VALUE) throw new IllegalStateException("Foundation does not touch its platform: " + spec);
			int bottomY = capY - top;
			for (var block : source) {
				BlockPos p = transform(block.pos(), station.rotation).offset(station.origin).offset(0, bottomY, 0);
				if (p.getX() < -padding || p.getX() >= 48+padding || p.getZ() < -padding || p.getZ() >= 48+padding)
					throw new IllegalStateException("Foundation outside owning cell: " + spec);
				BlockState state = block.state().rotate(station.rotation);
				// Authored heights are 47 or 48; clip the buried bottom at Y=0.
				boolean reservedFloor=padding>0 && p.getY()>=spec.floorY && p.getX()>=0 && p.getX()<48 && p.getZ()>=0 && p.getZ()<48;
				if (p.getY() >= 0 && !reservedFloor) put(result, p, state, block.nbt());
				if (block.pos().getY() == 0) for (int y = 0; y < bottomY; y++) put(result, p.atY(y), state, null);
				if (block.pos().getY() == top) {
					Integer floor = underside.get(p.atY(0));
					if (floor != null) for (int y = p.getY() + 1; y < floor; y++) put(result, p.atY(y), state, null);
				}
			}
		}
		if (padding>0) return encode(result.values().stream().map(b -> new StructureTemplate.StructureBlockInfo(b.pos().offset(padding,0,padding),b.state(),b.nbt())).toList(),48+2*padding,spec.floorY+NetherMegaSolids.PATTERN_RAISE,48+2*padding);
		return encode(result.values().stream().toList(), spec.floorY + (spec.low == null ? 0 : 12));
	}

	static List<Station> foundationStations(Spec spec, int width, int length) {
		if (spec.narrow) {
			if ((width != 3 && width != 4) || (length != 1 && length != 3)) throw new IllegalArgumentException("Extra-small foundations require a 3/4-wide, 1/3-deep capital");
			int transverse = length == 1 ? (48 - width) / 2 : 23;
			List<Station> result = new ArrayList<>();
			for (int i = 0; i < 4; i++) if ((spec.mask & 1 << i) != 0) {
				Rotation r = NetherMegaStructure.rotationForPorts(1, 1 << i);
				result.add(new Station(NetherMegaNarrowLayouts.rotate(new BlockPos(transverse, 0, 7), r), r));
			}
			return result;
		}
		if (!spec.platform) {
			if (spec.densePillars3) return densePillars3Stations(spec.mask, width, length);
			return spec.densePillars7 ? denseStations(spec.mask, width, length) : stations(spec.mask, width, length);
		}
		if (spec.solidMask > 0 && width == 48 && length == 48) return List.of(new Station(BlockPos.ZERO, Rotation.NONE));
		if (spec.solidMask > 0 && (width == 50 || width == 52) && length == width) return List.of(new Station(new BlockPos(-(width-48)/2,0,-(width-48)/2), Rotation.NONE));
		if (spec.solidMask <= 0) return List.of(new Station(new BlockPos((48 - width) / 2, 0, (48 - length) / 2), Rotation.NONE));
		int authored = switch (Integer.bitCount(spec.solidMask)) {
			case 1 -> 4; // Authored solid dead end opens SOUTH.
			case 2 -> spec.solidMask == 5 || spec.solidMask == 10 ? 5 : 6; // N/S or E/S.
			case 3 -> 7; // N/E/S; the decorated closed face is WEST.
			default -> 15;
		};
		int x = (authored & 2) != 0 && (authored & 8) == 0 ? 48 - width : (48 - width) / 2;
		int z = (authored & 4) != 0 && (authored & 1) == 0 ? 48 - length : (48 - length) / 2;
		Rotation rotation = NetherMegaStructure.rotationForPorts(authored, spec.solidMask);
		return List.of(new Station(NetherMegaStructure.rotateCellOrigin(new BlockPos(x, 0, z), rotation), rotation));
	}

	/** Same two copies per arm as P7, retaining P3's original small capital and
	 * shaft. Center one pillar in each 12-block bay; never reshape the source NBT. */
	static List<Station> densePillars3Stations(int mask, int width, int length) {
		if (width != 5 || length != 5) throw new IllegalArgumentException("Dense pillars_3 require a 5x5 footprint");
		List<Station> result = new ArrayList<>();
		for (int index = 0; index < SIDES.length; index++) {
			if ((mask & (1 << index)) == 0) continue;
			Rotation rotation = NetherMegaStructure.rotationForPorts(1, 1 << index);
			for (int along : new int[]{3, 15}) result.add(new Station(
				NetherMegaStructure.rotateCellOrigin(new BlockPos(21, 0, along), rotation), rotation));
		}
		return result;
	}

	/** Tile each 24-block arm with two 12-block capitals; junction capitals merge.
	 * Straight neighbours then share the same 12-block pitch across cell borders.
	 * Shafts remain the authored four blocks long, preserving the arches below. */
	static List<Station> denseStations(int mask, int width, int length) {
		if (width != 6 || length != 12) throw new IllegalArgumentException("Dense pillars_7 require a 6x12 footprint");
		List<Station> result = new ArrayList<>();
		for (int index = 0; index < SIDES.length; index++) {
			if ((mask & (1 << index)) == 0) continue;
			Rotation rotation = NetherMegaStructure.rotationForPorts(1, 1 << index);
			for (int along : new int[]{0, 12}) result.add(new Station(
				NetherMegaStructure.rotateCellOrigin(new BlockPos(21, 0, along), rotation), rotation));
		}
		return result;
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
		return blocks(template, false);
	}
	static List<StructureTemplate.StructureBlockInfo> blocks(StructureTemplate template, boolean includeAir) {
		CompoundTag data = template.save(new CompoundTag());
		ListTag palette = data.getList("palette", 10);
		if (palette.isEmpty()) {
			if (data.getList("blocks", 10).isEmpty()) return List.of();
			throw new IllegalArgumentException("Blocks require a single, nonempty template palette");
		}
		List<BlockState> states = new ArrayList<>();
		for (int i = 0; i < palette.size(); i++) states.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(i)));
		List<StructureTemplate.StructureBlockInfo> result = new ArrayList<>();
		ListTag blocks = data.getList("blocks", 10);
		for (int i = 0; i < blocks.size(); i++) {
			CompoundTag block = blocks.getCompound(i);
			BlockState state = states.get(block.getInt("state"));
			if (!includeAir && state.isAir() || state.is(Blocks.STRUCTURE_VOID) || state.is(Blocks.STRUCTURE_BLOCK)) continue;
			ListTag pos = block.getList("pos", 3);
			result.add(new StructureTemplate.StructureBlockInfo(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)),
				state, block.contains("nbt", 10) ? block.getCompound("nbt").copy() : null));
		}
		return result;
	}

	private static void put(Map<BlockPos, StructureTemplate.StructureBlockInfo> blocks, BlockPos pos, BlockState state, CompoundTag nbt) {
		blocks.put(pos, new StructureTemplate.StructureBlockInfo(pos, state, nbt));
	}

	static StructureTemplate encode(List<StructureTemplate.StructureBlockInfo> blocks, int height) {
		return encode(blocks, 48, height, 48);
	}

	static StructureTemplate encode(List<StructureTemplate.StructureBlockInfo> blocks, int width, int height, int depth) {
		CompoundTag data = new CompoundTag();
		data.put("size", ints(width, height, depth));
		data.put("entities", new ListTag());
		Map<BlockState, Integer> indices = new LinkedHashMap<>();
		ListTag entries = new ListTag();
		for (var block : blocks) {
			CompoundTag entry = new CompoundTag();
			entry.put("pos", ints(block.pos().getX(), block.pos().getY(), block.pos().getZ()));
			entry.putInt("state", indices.computeIfAbsent(block.state(), ignored -> indices.size()));
			if (block.nbt() != null) entry.put("nbt", NetherPistonCycle.freshTemplateTag(block.nbt()).copy());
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

	record Station(BlockPos origin, Rotation rotation) {}
	private record CacheKey(StructureTemplate support, Spec spec) {}
	record Spec(int mask, Direction low, int floorY, boolean platform, int solidMask, boolean legacy, boolean densePillars7, int version, boolean narrow, boolean densePillars3, int solidPattern) {
		Spec(int mask, Direction low, int floorY, boolean platform, int solidMask, boolean legacy, boolean densePillars7, int version, boolean narrow, boolean densePillars3) {
			this(mask,low,floorY,platform,solidMask,legacy,densePillars7,version,narrow,densePillars3,1);
		}
		Spec withPattern(int variant) { return new Spec(mask,low,floorY,platform,solidMask,legacy,densePillars7,version,narrow,densePillars3,variant); }
		Spec(int mask, Direction low, int floorY) { this(mask, low, floorY, false, -1, true, false, 1, false, false); }
		Spec(int mask, Direction low, int floorY, boolean platform, int solidMask, boolean legacy) { this(mask, low, floorY, platform, solidMask, legacy, false, legacy ? 1 : 2, false, false); }
		Spec(int mask, Direction low, int floorY, boolean platform, int solidMask, boolean legacy, boolean densePillars7) { this(mask, low, floorY, platform, solidMask, legacy, densePillars7, legacy ? 1 : 3, false, false); }
		Spec(int mask, Direction low, int floorY, boolean platform, int solidMask, boolean legacy, boolean densePillars7, boolean densePillars3) { this(mask, low, floorY, platform, solidMask, legacy, densePillars7, legacy ? 1 : 5, false, densePillars3); }
		static Spec narrow(int mask, int floorY) { return new Spec(mask, null, floorY, false, -1, false, false, 4, true, false); }
		ResourceLocation module() {
			if (legacy) return NetherMegaStructure.legacyTemplateForMask(mask, low != null);
			if (narrow) return NetherMegaNarrowLayouts.id(mask);
			return platform ? NetherMegaStructure.PLATFORM : NetherMegaStructure.templateForMask(mask, low != null);
		}
		CompoundTag save() {
			CompoundTag tag = new CompoundTag();
			tag.putInt("Mask", mask);
			tag.putInt("FloorY", floorY);
			if (!legacy) {
				tag.putInt("Version", version);
				tag.putBoolean("Platform", platform);
				tag.putInt("SolidMask", solidMask);
				if (version >= 3) tag.putBoolean("DensePillars7", densePillars7);
				if (version >= 4) tag.putBoolean("Narrow", narrow);
				if (version >= 5) tag.putBoolean("DensePillars3", densePillars3);
				if (solidPattern!=1) tag.putInt("SolidPattern",solidPattern);
			}
			if (low != null) tag.putString("Low", low.getName());
			return tag;
		}

		static Spec load(CompoundTag tag) {
			return new Spec(tag.getInt("Mask"), tag.contains("Low") ? Direction.byName(tag.getString("Low")) : null,
				tag.getInt("FloorY"), tag.getBoolean("Platform"), tag.contains("SolidMask") ? tag.getInt("SolidMask") : -1, tag.getInt("Version") < 2,
				tag.getInt("Version") >= 3 && tag.getBoolean("DensePillars7"), Math.max(1, tag.getInt("Version")), tag.getInt("Version") >= 4 && tag.getBoolean("Narrow"),
				tag.getInt("Version") >= 5 && tag.getBoolean("DensePillars3"),tag.getInt("SolidPattern")==2 ? 2 : 1);
		}
	}
}
