package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;
import java.util.function.Function;

/** The authored 17-square pads, aligned to the existing six-wide corridor ports.
 * Each room has a 17-square interior and its authored one-block perimeter wall. */
public final class NetherMegaRooms {
	private NetherMegaRooms() {}
	public record Settings(double chance, double additionalChance, double deadEndChance, double towerChance, double solidChance, double upperTowerChance) {
		public static final Settings DEFAULT = new Settings(.05, .05, .50, .10, .20, .50);
		public Settings(double chance, double additionalChance, double deadEndChance) { this(chance,additionalChance,deadEndChance,.10,.20,.50); }
		public Settings(double chance, double additionalChance, double deadEndChance, double towerChance, double solidChance) { this(chance,additionalChance,deadEndChance,towerChance,solidChance,.50); }
		public static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.doubleRange(0, 1).optionalFieldOf("chance", .05).forGetter(Settings::chance),
			Codec.doubleRange(0, 1).optionalFieldOf("additional_chance", .05).forGetter(Settings::additionalChance),
			Codec.doubleRange(0, 1).optionalFieldOf("dead_end_chance", .50).forGetter(Settings::deadEndChance),
			Codec.doubleRange(0, 1).optionalFieldOf("tower_chance", .10).forGetter(Settings::towerChance),
			Codec.doubleRange(0, 1).optionalFieldOf("solid_small_chance", .20).forGetter(Settings::solidChance),
			Codec.doubleRange(0, 1).optionalFieldOf("floor_two_tower_chance", .50).forGetter(Settings::upperTowerChance)
		).apply(i, Settings::new));
	}
	record Slot(int x, int z, Direction entrance, int start) {
		boolean contains(BlockPos p) { return p.getX() >= x - 1 && p.getX() <= x + 17 && p.getZ() >= z - 1 && p.getZ() <= z + 17; }
		BlockPos door(int lane, int y, int depth) {
			return switch (entrance) {
				case NORTH -> new BlockPos(start + lane, y, z - 1 + depth);
				case EAST -> new BlockPos(x + 17 - depth, y, start + lane);
				case WEST -> new BlockPos(x - 1 + depth, y, start + lane);
				case SOUTH -> new BlockPos(start + lane, y, z + 17 - depth);
				default -> throw new IllegalStateException();
			};
		}
	}
	private static final Slot NW = new Slot(3, 3, Direction.EAST, 9), NE = new Slot(28, 3, Direction.WEST, 9),
		SW = new Slot(3, 28, Direction.NORTH, 9), SE = new Slot(28, 28, Direction.NORTH, 34);
	static List<Slot> slots(String module) {
		return switch (module) {
			case "corner_small" -> List.of(NW, SW, new Slot(28, 21, Direction.WEST, 21));
			case "crossroads_small", "three_way_crossroads_small" -> List.of(NW, NE, SW, SE);
			case "dead_end_small" -> List.of(new Slot(10, 24, Direction.NORTH, 21));
			default -> List.of(); // No invented slots without an authored _room reference.
		};
	}
	static int select(NetherMegaArchitecture.Spec spec, Settings settings) {
		List<Slot> slots = slots(spec.module());
		if (slots.isEmpty() || !Set.of("open_1", "open_2", "closed_1", "closed_2", "ribcage", "alley").contains(spec.set())) return 0;
		Random random = new Random(NetherMegaStructure.mix(spec.decorationSeed() ^ 0x524F4F4D534C4F54L, spec.cellX(), spec.cellZ()));
		if (random.nextDouble() >= (spec.module().equals("dead_end_small") ? settings.deadEndChance : settings.chance)) return 0;
		int first = random.nextInt(slots.size()), result = 1 << first;
		// The additional roll is conditional on a first room and never repeats its slot.
		if (slots.size() > 1 && random.nextDouble() < settings.additionalChance) {
			int second = random.nextInt(slots.size() - 1); if (second >= first) second++;
			result |= 1 << second;
		}
		return result;
	}
	static ResourceLocation design(String set) { return ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "nether_megastructure/architecture/room/" + set); }
	static int towerVariant(NetherMegaArchitecture.Spec spec, int index, Settings settings) {
		return towerVariant(spec,index,settings,46);
	}
	static int towerVariant(NetherMegaArchitecture.Spec spec, int index, Settings settings, int floorY) {
		Random random = new Random(NetherMegaStructure.mix(spec.decorationSeed() ^ 0x524F4F4D544F5745L,index,0));
		return random.nextDouble() < (floorY == NetherMegaStructure.FLOOR_TWO_Y ? settings.upperTowerChance() : settings.towerChance()) ? 1+random.nextInt(2) : 0;
	}
	static boolean solidSmall(NetherMegaArchitecture.Spec spec, int index, Settings settings) {
		return new Random(NetherMegaStructure.mix(spec.decorationSeed() ^ 0x524F4F4D534F4C49L,index,0)).nextDouble() < settings.solidChance();
	}
	static void apply(Map<BlockPos, StructureBlockInfo> blocks, NetherMegaArchitecture.Spec spec, int selected,
		Function<ResourceLocation, StructureTemplate> loader) {
		apply(blocks,spec,selected,0,loader);
	}
	static void apply(Map<BlockPos, StructureBlockInfo> blocks, NetherMegaArchitecture.Spec spec, int selected, int exclusiveRooms,
		Function<ResourceLocation, StructureTemplate> loader) {
		apply(blocks,spec,selected,exclusiveRooms,0,loader);
	}
	static void apply(Map<BlockPos, StructureBlockInfo> blocks, NetherMegaArchitecture.Spec spec, int selected, int exclusiveRooms, int roomVariants,
		Function<ResourceLocation, StructureTemplate> loader) {
		if (selected == 0) return;
		int towerRooms=0;
		for(int i=0;i<4;i++) if((roomVariants >> (i*2) & 3)!=0 && (selected & 1<<i)!=0) towerRooms |= 1<<i;
		Map<BlockPos,StructureBlockInfo> original = towerRooms==0 ? Map.of() : new LinkedHashMap<>(blocks);
		selected &= ~towerRooms; // No normal 19x19 pad or roof joints under towers.
		StructureTemplate room = loader.apply(design(spec.set()));
		if (room.getSize().getX() == 0) return;
		if (room.getSize().getX() != 19 || room.getSize().getZ() != 19) throw new IllegalArgumentException("Room designs must have a 17-square interior plus perimeter walls");
		Rotation rotation = NetherMegaStructure.rotationForMask(spec.mask(), null);
		List<Slot> slots = slots(spec.module());
		Map<BlockPos, StructureBlockInfo> roomBlocks = new LinkedHashMap<>();
		for (var b : NetherMegaSupports.blocks(room, true)) roomBlocks.put(b.pos(), b);
		if (spec.set().equals("closed_1")) NetherMegaWindows.applyToModule(roomBlocks, "room", spec.window(), loader.apply(NetherMegaWindows.SOURCE));
		for (int index = 0; index < slots.size(); index++) if ((selected & 1 << index) != 0) {
			Slot slot = slots.get(index);
			// Room walls own the shared boundary. Remove the old end wall/rails,
			// including overhangs inside the annex, before adding the room shell.
			Set<BlockPos> footprint = new HashSet<>();
			for (int x = slot.x - 1; x <= slot.x + 17; x++) for (int z = slot.z - 1; z <= slot.z + 17; z++)
				footprint.add(NetherMegaStructure.rotateCellOrigin(new BlockPos(x, 0, z), rotation));
			if (spec.set().equals("alley")) NetherMegaTrees.clearIntersecting(blocks, p -> p.getY() >= 2 && footprint.contains(p.atY(0)));
			blocks.keySet().removeIf(p -> p.getY() >= 2 && footprint.contains(p.atY(0)));
			// The 19-square perimeter belongs to the authored architecture, not
			// an extra generated plinth. Only build the actual 17-square layout pad.
			for(int x=slot.x;x<slot.x+17;x++) for(int z=slot.z;z<slot.z+17;z++) for(int y=0;y<2;y++)
				put(blocks,NetherMegaStructure.rotateCellOrigin(new BlockPos(x,y,z),rotation),Blocks.NETHER_BRICKS.defaultBlockState(),null);
			if ((roomVariants >> (index*2) & 3) == 0) for (var b : roomBlocks.values()) {
				BlockPos p = NetherMegaStructure.rotateCellOrigin(b.pos().offset(slot.x - 1, 1, slot.z - 1), rotation);
				put(blocks, p, b.state().rotate(rotation), b.nbt());
			}
		}
		if (spec.set().equals("closed_1")) {
			// Do not leave half a window next to a door. The common wall becomes
			// masonry; the three outside facades keep this zone's window design.
			for (int i = 0; i < slots.size(); i++) if ((selected & 1 << i) != 0) {
				Slot slot = slots.get(i); int from = (slot.entrance == Direction.NORTH || slot.entrance == Direction.SOUTH ? slot.x : slot.z) - 1 - slot.start;
				for (int lane = from; lane < from + 19; lane++) for (int y = 3; y <= 8; y++)
					put(blocks, NetherMegaStructure.rotateCellOrigin(slot.door(lane, y, 0), rotation), Blocks.NETHER_BRICKS.defaultBlockState(), null);
				Set<BlockPos> neck = new HashSet<>();
				for (int lane = 0; lane < 6; lane++) for (int depth = -2; depth <= 2; depth++) neck.add(slot.door(lane, 3, depth));
				for (var facade : NetherMegaWindows.slots(spec.module())) {
					boolean overlaps = false;
					for (int lane = 0; lane < 6; lane++) if (neck.contains(facade.position(lane, 3))) overlaps = true;
					if (overlaps) for (int lane = 0; lane < 6; lane++) for (int y = 3; y <= 8; y++)
						put(blocks, NetherMegaStructure.rotateCellOrigin(facade.position(lane, y), rotation), Blocks.NETHER_BRICKS.defaultBlockState(), null);
				}
			}
		}
		// Openings are cut after all wall merges, so no later room can reseal one.
		for (int index = 0; index < slots.size(); index++) if ((selected & 1 << index) != 0) {
			Slot slot = slots.get(index);
			boolean closed = spec.set().equals("closed_1") || spec.set().equals("closed_2");
			NetherMegaRoomJoints.prepare(blocks, slot, spec.set(), rotation);
			int height = spec.set().equals("closed_1") ? 9 : spec.set().equals("closed_2") ? 6 : spec.set().equals("ribcage") ? 5 : 12;
			Set<BlockPos> opening = new HashSet<>();
			for (int lane = 0; lane < 6; lane++) for (int y = 2; y <= height; y++) for (int depth = -2; depth <= 2; depth++)
				opening.add(NetherMegaStructure.rotateCellOrigin(slot.door(lane, y, depth), rotation));
			if (spec.set().equals("alley")) NetherMegaTrees.clearIntersecting(blocks, opening::contains);
			for (int lane = 0; lane < 6; lane++) for (int y = 2; y <= height; y++) for (int depth = -2; depth <= 2; depth++)
				put(blocks, NetherMegaStructure.rotateCellOrigin(slot.door(lane, y, depth), rotation), Blocks.AIR.defaultBlockState(), null);
			if (closed && (exclusiveRooms & 1 << index) == 0) {
				int variant = 1 + (int) Math.floorMod(NetherMegaStructure.mix(spec.decorationSeed() ^ 0x524F4F4D444F4F52L, index, 0), 2);
				var doorway = loader.apply(ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID,
					"nether_megastructure/decor/doorway_" + (spec.set().equals("closed_1") ? "tall" : "small") + "_" + variant));
				Rotation facing = NetherMegaStructure.rotationForPorts(1, WorldSide.bit(slot.entrance));
				for (var b : NetherMegaSupports.solidBlocks(doorway)) {
					int lane = slot.entrance == Direction.EAST || slot.entrance == Direction.NORTH ? b.pos().getX() : 5 - b.pos().getX();
					BlockPos p = NetherMegaStructure.rotateCellOrigin(slot.door(lane, b.pos().getY() + 1, 0), rotation);
					put(blocks, p, b.state().rotate(facing).rotate(rotation), b.nbt());
				}
			}
			NetherMegaRoomJoints.finish(blocks, slot, spec.set(), rotation);
		}
		// Compose tower architecture after ordinary joint preparation. In
		// particular open_1's connected-ornament cleanup must never eat a tower.
		NetherMegaRoomTowers.applyAll(blocks,original,spec,towerRooms,roomVariants,loader);
	}
	static List<NetherMegaSupports.Station> supportStations(NetherMegaArchitecture.Spec spec, int selected, int width, int depth) {
		List<NetherMegaSupports.Station> result = new ArrayList<>(); Rotation rotation = NetherMegaStructure.rotationForMask(spec.mask(), null);
		var slots = slots(spec.module());
		for (int i = 0; i < slots.size(); i++) if ((selected & 1 << i) != 0) {
			var slot = slots.get(i);
			BlockPos origin = new BlockPos(slot.x + (17 - width) / 2, 0, slot.z + (17 - depth) / 2);
			result.add(new NetherMegaSupports.Station(NetherMegaStructure.rotateCellOrigin(origin, rotation), rotation));
		}
		return result;
	}
	private static void put(Map<BlockPos, StructureBlockInfo> blocks, BlockPos p, net.minecraft.world.level.block.state.BlockState state, net.minecraft.nbt.CompoundTag nbt) {
		if (p.getX() < 0 || p.getX() >= 48 || p.getZ() < 0 || p.getZ() >= 48) throw new IllegalArgumentException("Room escaped module cell");
		blocks.put(p, new StructureBlockInfo(p, state, nbt));
	}
	private static final class WorldSide { static int bit(Direction d) { return switch (d) { case NORTH -> 1; case EAST -> 2; case SOUTH -> 4; case WEST -> 8; default -> 0; }; } }
}
