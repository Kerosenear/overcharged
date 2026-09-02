package name.modid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import java.util.*;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/** Loot is selected on final, eroded geometry, and saved independently of chunk RNG. */
public final class NetherMegaLoot {
	public record Settings(double chance, double secondChance, double deadEndChance, double deadEndSecondChance,
		double closedChance, double closedSecondChance, double roomChance, double roomSecondChance, double thickColumnsChance) {
		public static final Settings DEFAULT = new Settings(.03, .03, .30, .30, .06, .06, .30, .30, .80);
		public Settings(double first, double second, double dead, double deadSecond) { this(first,second,dead,deadSecond,.06,.06,.30,.30,.80); }
		public static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.doubleRange(0, 1).optionalFieldOf("chance", .03).forGetter(Settings::chance),
			Codec.doubleRange(0, 1).optionalFieldOf("second_chance", .03).forGetter(Settings::secondChance),
			Codec.doubleRange(0, 1).optionalFieldOf("dead_end_chance", .30).forGetter(Settings::deadEndChance),
			Codec.doubleRange(0, 1).optionalFieldOf("dead_end_second_chance", .30).forGetter(Settings::deadEndSecondChance),
			Codec.doubleRange(0, 1).optionalFieldOf("closed_chance", .06).forGetter(Settings::closedChance),
			Codec.doubleRange(0, 1).optionalFieldOf("closed_second_chance", .06).forGetter(Settings::closedSecondChance),
			Codec.doubleRange(0, 1).optionalFieldOf("room_chance", .30).forGetter(Settings::roomChance),
			Codec.doubleRange(0, 1).optionalFieldOf("room_second_chance", .30).forGetter(Settings::roomSecondChance),
			Codec.doubleRange(0, 1).optionalFieldOf("thick_columns_chance", .80).forGetter(Settings::thickColumnsChance)
		).apply(i, Settings::new));
	}
	static final String TABLE = "minecraft:chests/end_city_treasure";
	record Chest(BlockPos pos, Direction facing, long seed) {}
	record Spec(List<Chest> chests) {
		Spec { chests = List.copyOf(chests); }
		CompoundTag save() {
			CompoundTag tag = new CompoundTag(); ListTag entries = new ListTag(); tag.putInt("Version", 1);
			for (var c : chests) { CompoundTag t = new CompoundTag(); t.putInt("X", c.pos.getX()); t.putInt("Y", c.pos.getY()); t.putInt("Z", c.pos.getZ());
				t.putString("Facing", c.facing.getName()); t.putLong("Seed", c.seed); entries.add(t); }
			tag.put("Chests", entries); return tag;
		}
		static Spec load(CompoundTag tag) {
			List<Chest> chests = new ArrayList<>(); ListTag entries = tag.getList("Chests", 10);
			for (int i = 0; i < entries.size(); i++) { var t = entries.getCompound(i);
				chests.add(new Chest(new BlockPos(t.getInt("X"), t.getInt("Y"), t.getInt("Z")), Direction.byName(t.getString("Facing")), t.getLong("Seed"))); }
			return new Spec(chests);
		}
	}
	static int count(long seed, int x, int z, NetherMegaPlanner.Tile tile, Settings settings) {
		return count(seed,x,z,tile,settings,null);
	}
	static int count(long seed, int x, int z, NetherMegaPlanner.Tile tile, Settings settings, NetherMegaArchitecture.Spec architecture) {
		if (tile == null || tile.platform() || !tile.biome().equals("default")) return 0;
		boolean dead = tile.moduleName().equals("dead_end");
		boolean closed = architecture != null && Set.of("closed_1","closed_2").contains(architecture.set());
		Random random = new Random(NetherMegaStructure.mix(seed ^ 0x4348455354524F4CL, x, z));
		return roll(random, dead ? settings.deadEndChance : closed ? settings.closedChance : settings.chance,
			dead ? settings.deadEndSecondChance : closed ? settings.closedSecondChance : settings.secondChance);
	}
	private static int roll(Random random, double first, double second) {
		return random.nextDouble() < first ? 1 + (random.nextDouble() < second ? 1 : 0) : 0;
	}
	static int roomCount(long seed, int x, int z, int slot, Settings settings) {
		return roll(new Random(NetherMegaStructure.mix(seed ^ 0x524F4F4D4C4F4F54L ^ slot * 0x9E3779B97F4A7C15L,x,z)),settings.roomChance,settings.roomSecondChance);
	}
	static Spec plan(long seed, int x, int z, NetherMegaPlanner.Tile tile, Settings settings,
		NetherMegaAssembly.Spec assembly, Function<ResourceLocation, StructureTemplate> loader) {
		return plan(seed,x,z,tile,settings,assembly,List.of(),loader);
	}
	static Spec plan(long seed, int x, int z, NetherMegaPlanner.Tile tile, Settings settings,
		NetherMegaAssembly.Spec assembly, List<NetherMegaDecor.Placement> decorations, Function<ResourceLocation, StructureTemplate> loader) {
		if (tile == null) return new Spec(List.of());
		List<Chest> chosen = new ArrayList<>();
		long spotSeed = NetherMegaStructure.mix(seed ^ 0x434845535453504FL, x, z);
		var architecture = assembly == null ? null : assembly.architecture();
		List<Integer> tickets = new ArrayList<>();
		for (int n = count(seed,x,z,tile,settings,architecture); n > 0; n--) tickets.add(-1);
		Map<Integer,Set<BlockPos>> rooms = new HashMap<>();
		if (assembly != null && tile.biome().equals("default") && !tile.platform()) {
			var slots = NetherMegaRooms.slots(architecture.module()); var rotation = NetherMegaStructure.rotationForMask(tile.mask(),tile.low());
			for (int i = 0; i < slots.size(); i++) if ((assembly.rooms() & 1 << i) != 0) {
				var slot = slots.get(i); Set<BlockPos> area = new HashSet<>();
				for (int dx = 0; dx < 17; dx++) for (int dz = 0; dz < 17; dz++) area.add(NetherMegaStructure.rotateCellOrigin(new BlockPos(slot.x()+dx,0,slot.z()+dz),rotation));
				// Keep exclusive rooms in the scope map so ordinary module tickets
				// cannot sneak into them; they receive no room-specific tickets.
				rooms.put(i,area);
				if ((assembly.towerRooms() & 1 << i) == 0)
					for (int n = roomCount(seed,x,z,i,settings); n > 0; n--) tickets.add(i);
			}
		}
		if (!tickets.isEmpty()) {
			var geometry = assembly == null ? layout(tile,loader) : NetherMegaAssembly.template(loader,assembly);
			List<Chest> spots = spots(geometry,spotSeed,tile.low() == null ? 2 : 14);
			Map<Integer,List<Chest>> rooftops=new HashMap<>();
			if (assembly!=null && assembly.roomVariants()!=0) {
				var highSpots=spots(geometry,spotSeed,Integer.MAX_VALUE);
				for (var room : rooms.entrySet()) if (assembly.roomVariant(room.getKey())!=0) {
					// Never fall back to a chest downstairs if erosion removed the roof.
					var candidates=highSpots.stream().filter(c -> c.pos.getY()>=NetherMegaRoomTowers.TOP_WALK_Y-1 && room.getValue().contains(c.pos.atY(0))).toList();
					int top=candidates.stream().mapToInt(c -> c.pos.getY()).max().orElse(Integer.MAX_VALUE);
					rooftops.put(room.getKey(),candidates.stream().filter(c -> c.pos.getY()==top).toList());
				}
			}
			Collections.shuffle(tickets,new Random(spotSeed));
			for (int scope : tickets) {
				if (chosen.size() >= 2) break;
				for (var c : rooftops.getOrDefault(scope,spots)) {
					boolean inScope = scope < 0 ? rooms.values().stream().noneMatch(area -> area.contains(c.pos.atY(0))) : rooms.get(scope).contains(c.pos.atY(0));
					if (!inScope || chosen.stream().anyMatch(other -> other.pos.distManhattan(c.pos) < 3)) continue;
					chosen.add(c); break;
				}
			}
		}
		for (var decor : decorations) if (chosen.size() < 2 && decor.template().getPath().endsWith("/thick_columns")) {
			var source = NetherMegaDecorGeometry.template(loader.apply(decor.template()),decor.variant());
			var chest = thick(source,spotSeed,settings.thickColumnsChance);
			if (chest != null) chosen.add(new Chest(StructureTemplate.transform(chest.pos,Mirror.NONE,decor.rotation(),BlockPos.ZERO).offset(decor.localOrigin()).above(),decor.rotation().rotate(chest.facing),chest.seed));
		}
		return new Spec(chosen);
	}
	static Chest thick(StructureTemplate source, long seed, double chance) {
		Random random = new Random(NetherMegaStructure.mix(seed ^ 0x544849434B4C4F4FL,0,0));
		if (random.nextDouble() >= chance) return null;
		var blocks = NetherMegaSupports.solidBlocks(source); int top = blocks.stream().mapToInt(b -> b.pos().getY()).max().orElse(-1);
		Set<BlockPos> occupied = new HashSet<>(); blocks.forEach(b -> occupied.add(b.pos()));
		var candidates = blocks.stream().filter(b -> b.pos().getY() == top && occupied.contains(b.pos().below()))
			.sorted(Comparator.comparingLong(b -> b.pos().asLong())).toList();
		if (candidates.isEmpty()) return null;
		BlockPos p = candidates.get(random.nextInt(candidates.size())).pos();
		return new Chest(p, p.getX() < source.getSize().getX()/2 ? Direction.WEST : Direction.EAST,random.nextLong());
	}
	static StructureTemplate layout(NetherMegaPlanner.Tile tile, Function<ResourceLocation, StructureTemplate> loader) {
		var source = loader.apply(tile.template()); Rotation rotation = NetherMegaStructure.rotationForMask(tile.mask(), tile.low());
		BlockPos origin = NetherMegaStructure.placementFor(tile.template(), rotation, 0, 0, 0);
		List<StructureBlockInfo> blocks = new ArrayList<>();
		for (var b : NetherMegaSupports.blocks(source, true)) { var p = StructureTemplate.transform(b.pos(), Mirror.NONE, rotation, BlockPos.ZERO).offset(origin);
			blocks.add(new StructureBlockInfo(p, b.state().rotate(rotation), b.nbt())); }
		return NetherMegaSupports.encode(blocks, 16);
	}
	static Spec place(StructureTemplate geometry, int count, long seed, int maxWalkY) {
		List<Chest> chosen = new ArrayList<>();
		if (count <= 0) return new Spec(chosen);
		for (Chest c : spots(geometry,seed,maxWalkY)) {
			if (chosen.stream().anyMatch(other -> other.pos.distManhattan(c.pos) < 3)) continue;
			chosen.add(c); if (chosen.size() == Math.min(2,count)) break;
		}
		return new Spec(chosen);
	}
	private static List<Chest> spots(StructureTemplate geometry, long seed, int maxWalkY) {
		Map<BlockPos, StructureBlockInfo> blocks = new HashMap<>(); for (var b : NetherMegaSupports.solidBlocks(geometry)) blocks.put(b.pos(), b);
		List<Chest> spots = new ArrayList<>();
		for (var b : blocks.values()) {
			BlockPos p = b.pos().above();
			if (p.getX() < 2 || p.getX() > 45 || p.getZ() < 2 || p.getZ() > 45 || p.getY() > maxWalkY) continue;
			// Preserve the central two-wide corridor and every external port.
			if (p.getX() == 23 || p.getX() == 24 || p.getZ() == 23 || p.getZ() == 24) continue;
			if (!free(blocks, p) || !free(blocks, p.above()) || !floor(b)) continue;
			for (Direction d : NetherMegaPlanner.SIDES) {
				BlockPos front = p.relative(d); var foot = blocks.get(front.below());
				if (wall(blocks.get(p.relative(d.getOpposite()))) && foot != null && floor(foot) && free(blocks, front) && free(blocks, front.above())) {
					spots.add(new Chest(p, d, NetherMegaStructure.mix(seed, p.getX() ^ p.getY() << 16, p.getZ()))); break;
				}
			}
		}
		spots.sort(Comparator.<Chest>comparingLong(c -> c.seed).thenComparingLong(c -> c.pos.asLong()));
		return spots;
	}
	private static boolean wall(StructureBlockInfo b) {
		return b != null && (b.state().is(Blocks.NETHER_BRICKS) || b.state().is(Blocks.CRACKED_NETHER_BRICKS)
			|| b.state().is(Blocks.NETHER_BRICK_WALL) || b.state().is(Blocks.NETHER_BRICK_SLAB) || b.state().is(Blocks.NETHER_BRICK_STAIRS));
	}
	private static boolean free(Map<BlockPos, StructureBlockInfo> b, BlockPos p) { return !b.containsKey(p) || b.get(p).state().isAir(); }
	private static boolean floor(StructureBlockInfo b) { return b.state().isFaceSturdy(EmptyBlockGetter.INSTANCE, b.pos(), Direction.UP); }
	static StructureTemplate template(Spec spec) {
		List<StructureBlockInfo> blocks = new ArrayList<>(); int height = 1;
		for (var c : spec.chests) {
			CompoundTag tag = new CompoundTag(); tag.putString("id", "minecraft:chest"); tag.putString("LootTable", TABLE); tag.putLong("LootTableSeed", c.seed);
			blocks.add(new StructureBlockInfo(c.pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, c.facing), tag)); height = Math.max(height, c.pos.getY() + 1);
		}
		return NetherMegaSupports.encode(blocks, height);
	}
}
