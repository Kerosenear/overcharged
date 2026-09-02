package name.modid;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import java.util.*;
import static name.modid.WorldGenerationChecks.*;

final class ArchitectureChecks {
	static void run() throws Exception {
		var config = BiomeChecks.config(); var settings = config.architecture();
		expect(settings.equals(NetherMegaArchitecture.Settings.DEFAULT), "shipped architecture defaults");
		expect(NetherMegaArchitecture.Settings.CODEC.parse(JsonOps.INSTANCE,
			JsonParser.parseString("{\"set_weights\":{\"open_1\":0}}")).error().isPresent(), "zero architecture weights");
		expect(NetherMegaArchitecture.Settings.CODEC.parse(JsonOps.INSTANCE,
			JsonParser.parseString("{\"min_zone_sectors\":6,\"max_zone_sectors\":3}")).error().isPresent(), "reversed architecture zone range");
		var planner = new NetherMegaPlanner(1, config); Map<ZoneKey, ZoneSample> zones = new HashMap<>();
		Map<NetherMegaPlanner.Cell, NetherMegaArchitecture.Spec> assignments = new HashMap<>();
		int columns = 0, eligible = 0, nullPlatforms = 0, stairsArchitected = 0, nullOldCity = 0, separatedStairs = 0, pipeArchitecture = 0;
		int ruinedModules = 0, modulesInRuinedZones = 0; boolean narrow = false;
		for (int z = -48; z < 96; z++) for (int x = -48; x < 96; x++) {
			var tile = planner.tile(x, z); var spec = planner.architecture(x, z);
			if (tile == null) continue;
			if (tile.platform()) { expect(spec == null, "architecture on platform"); nullPlatforms++; continue; }
			if (tile.low() != null) {
				expect(spec != null && spec.stairLow()==tile.low() && spec.module().equals("stairs_small"),"missing/misoriented stair architecture");
				expect(spec.template().getPath().contains("/architecture/stairs/"),"stair architecture used the layout directory name");
				expect(spec.equals(NetherMegaArchitecture.Spec.load(spec.save())),"stair architecture save roundtrip");
				assignments.put(new NetherMegaPlanner.Cell(x,z),spec); stairsArchitected++;
				var cell = new NetherMegaPlanner.Cell(x, z); var lower = cell.neighbour(tile.low()); var upper = cell.neighbour(tile.low().getOpposite());
				var lowSpec = planner.architecture(lower.x(), lower.z()); var highSpec = planner.architecture(upper.x(), upper.z());
				if(highSpec!=null) expect(spec.set().equals(highSpec.set()) && spec.window()==highSpec.window()
					&& spec.districtX()==highSpec.districtX() && spec.districtZ()==highSpec.districtZ(),"stairs did not inherit the upper-floor set");
				if (lowSpec != null && highSpec != null) {
					expect(lowSpec.districtX() != highSpec.districtX() || lowSpec.districtZ() != highSpec.districtZ(),
						"floor two inherited lower architecture at stair " + cell + ": lower=" + lower + "@" + planner.tile(lower.x(), lower.z()).floorY()
							+ " " + lowSpec + ", upper=" + upper + "@" + planner.tile(upper.x(), upper.z()).floorY() + " " + highSpec);
					separatedStairs++;
				}
				continue;
			}
			if (tile.biome().equals("old_city")) { expect(spec == null, "regular architecture in old_city"); nullOldCity++; continue; }
			expect(spec != null && spec.equals(NetherMegaArchitecture.Spec.load(spec.save())), "architecture spec roundtrip");
			expect(spec.cellX() == x && spec.cellZ() == z, "architecture lost module identity");
			expect(!tile.template().getPath().contains("_ruined") && !spec.template().getPath().contains("_ruined"),
				"authored ruined reference NBT was selected instead of procedural erosion");
			expect(!spec.ruined() || spec.zoneRuined(), "ruined module outside a ruined architecture zone");
			if (spec.ruined()) { ruinedModules++; expect(spec.ruinLevel() >= .20 && spec.ruinLevel() <= 1, "ruin severity range"); }
			if (spec.zoneRuined()) modulesInRuinedZones++;
			if (tile.narrow()) { narrow = true; expect(spec.module().endsWith("_extra_small"), "narrow formal set"); }
			var cell = new NetherMegaPlanner.Cell(x, z); assignments.put(cell, spec);
			if (tile.biome().equals("pipes")) {
				expect(spec.set().equals("pipes") && spec.variant().equals("pipe"), "pipes did not keep its exclusive architecture set");
				pipeArchitecture++;
				continue;
			}
			if (settings.columnsSets().contains(spec.set()) && tile.moduleName().equals("bridge")) { eligible++; if (spec.variant().equals("columns_1")) columns++; }
			else expect(spec.variant().equals(spec.set()), "columns in ineligible module/set");
			ZoneKey key = new ZoneKey(spec.districtX(), spec.districtZ());
			ZoneSample zone = zones.computeIfAbsent(key, ignored -> new ZoneSample(spec, tile.biome(), tile.floorY()));
			expect(zone.spec.set().equals(spec.set()) && zone.spec.window() == spec.window()
				&& zone.spec.zoneRuined() == spec.zoneRuined(), "zone identity/ruined marker changed by module");
			expect(zone.biome.equals(tile.biome()) && zone.floor == tile.floorY(), "architecture zone crossed biome/floor boundary");
			zone.members.add(cell);
		}
		expect(nullPlatforms > 0 && stairsArchitected > 0 && nullOldCity > 0 && separatedStairs > 0 && narrow && pipeArchitecture > 0,
			"architecture eligibility/floor separation/pipes coverage");
		Map<String, Integer> sets = new TreeMap<>(); int[] windows = new int[9]; int smallest = Integer.MAX_VALUE, largest = 0;
		Set<Integer> sizes = new HashSet<>(); int targetSized = 0, sizeable = 0, targetModules = 0, sizeableModules = 0, unavoidableSmall = 0;
		for (var zone : zones.values()) {
			sets.merge(zone.spec.set(), 1, Integer::sum); windows[zone.spec.window()]++;
			expect(connected(zone.members, planner), "disconnected architecture zone " + zone.spec);
			int size = architectureZoneEligibleCount(zone.members.iterator().next(), planner); smallest = Math.min(smallest, size); largest = Math.max(largest, size); sizes.add(size);
			if (size >= 16) { sizeable++; sizeableModules += size; if (size <= 40) { targetSized++; targetModules += size; } }
			else { int component = componentEligibleCount(zone.members.iterator().next(), planner);
				expect(component < 16 || nearPlanningBoundary(zone.spec, settings),
					"undersized architecture zone away from graph/planning boundary " + zone.spec + " size=" + size + " component=" + component); unavoidableSmall++; }
		}
		expect(sets.size() == 6, "all six sets");
		for (int n : sets.values()) expect(Math.abs(n / (double) zones.size() - 1.0 / 6) < .075, "set weight bias");
		for (int n : windows) expect(Math.abs(n / (double) zones.size() - 1.0 / 9) < .06, "window weight bias");
		expect(Math.abs(columns / (double) eligible - .25) < .035, "columns 25%");
		long ruinedZones = zones.values().stream().filter(z -> z.spec.zoneRuined()).count();
		expect(ruinedZones > zones.size() * .12 && ruinedZones < zones.size() * .32, "ruined-zone frequency " + ruinedZones + "/" + zones.size());
		expect(Math.abs(ruinedModules / (double) modulesInRuinedZones - .35) < .04, "ruined-module chance " + ruinedModules + "/" + modulesInRuinedZones);
		System.out.println("Architecture zone sizing: " + targetSized + "/" + zones.size() + " within 16..40, range=" + smallest + ".." + largest
			+ ", sizes=" + new TreeSet<>(sizes));
		expect(sizeable > 0 && targetSized / (double) sizeable > .80 && targetModules / (double) sizeableModules > .75 && sizes.size() >= 12,
			"architecture zones ignore 3..5-sector module targets");
		int closed = 0, closedWithNeighbour = 0, paired = 0;
		for (var entry : zones.entrySet()) if (entry.getValue().spec.set().equals("closed_1")) {
			closed++; Set<String> neighbours = neighbouringArchitectureSets(entry.getValue().members.iterator().next(), planner);
			if (!neighbours.isEmpty()) closedWithNeighbour++; if (neighbours.contains("closed_2")) paired++;
		}
		expect(closedWithNeighbour > 0 && paired / (double) closedWithNeighbour > .35,
			"closed neighbour bias absent: " + paired + "/" + closedWithNeighbour + " eligible, " + closed + " total");
		var again = new NetherMegaPlanner(1, config); var shuffled = new ArrayList<>(assignments.keySet()); Collections.reverse(shuffled);
		for (var cell : shuffled) expect(assignments.get(cell).equals(again.architecture(cell.x(), cell.z())), "architecture depends on query order");
		for (String only : settings.weights().keySet()) {
			var forced = new NetherMegaArchitecture.Settings(true, 8, 3, 5, 20.0 / 3, Map.of(only, 1.0), 1, 0, settings.columnsSets());
			var forcedConfig = new NetherMegaConfig(config.layout(), config.platforms(), config.foundations(), config.cracks(), config.biomes(), forced);
			var forcedPlanner = new NetherMegaPlanner(42, forcedConfig); boolean found = false;
			for (int z = -8; z <= 8 && !found; z++) for (int x = -8; x <= 8; x++) {
				var tile = forcedPlanner.tile(x, z); var spec = forcedPlanner.architecture(x, z);
				if (spec != null && tile != null && !tile.biome().equals("pipes")) { expect(spec.set().equals(only), "forced set " + only); found = true; break; }
			}
			expect(found, "no forced architecture sample");
		}
		int variants = geometry();
		System.out.println("PASS: architecture " + sets + "; windows=" + Arrays.toString(windows) + "; columns=" + columns + "/" + eligible
			+ "; zones=" + zones.size() + " (" + smallest + ".." + largest + " modules, " + unavoidableSmall + " boundary-limited); closed neighbours=" + paired + "/" + closedWithNeighbour + " eligible (" + closed + " total)"
			+ "; ruined zones/modules=" + ruinedZones + "/" + zones.size() + ", " + ruinedModules + "/" + modulesInRuinedZones
			+ "; " + variants + " fitted/rotated variants.");
	}
	private static boolean connected(Set<NetherMegaPlanner.Cell> members, NetherMegaPlanner planner) {
		if (members.isEmpty()) return false;
		Set<NetherMegaPlanner.Cell> reached = new HashSet<>(); ArrayDeque<NetherMegaPlanner.Cell> queue = new ArrayDeque<>();
		var first = members.iterator().next(); var zone = planner.architectureZone(first.x(), first.z()); queue.add(first);
		while (!queue.isEmpty()) {
			var cell = queue.remove(); if (!reached.add(cell)) continue; var tile = planner.tile(cell.x(), cell.z());
			for (int i = 0; i < SIDES.length; i++) {
				var n = cell.neighbour(SIDES[i]); var other = planner.tile(n.x(), n.z());
				if (other != null && zone.equals(planner.architectureZone(n.x(), n.z()))
					&& (tile.mask() & 1 << i) != 0 && (other.mask() & 1 << ((i + 2) & 3)) != 0) queue.add(n);
			}
		}
		return reached.containsAll(members);
	}
	private static int architectureZoneEligibleCount(NetherMegaPlanner.Cell first, NetherMegaPlanner planner) {
		Set<NetherMegaPlanner.Cell> reached = new HashSet<>(); ArrayDeque<NetherMegaPlanner.Cell> queue = new ArrayDeque<>();
		var zone = planner.architectureZone(first.x(), first.z()); queue.add(first); int eligible = 0;
		while (!queue.isEmpty()) {
			var cell = queue.remove(); if (!reached.add(cell)) continue; var tile = planner.tile(cell.x(), cell.z());
			if (tile == null || !Objects.equals(zone, planner.architectureZone(cell.x(), cell.z()))) continue;
			if (!tile.platform() && tile.low() == null && !tile.biome().equals("old_city")) eligible++;
			for (int i = 0; i < SIDES.length; i++) if ((tile.mask() & 1 << i) != 0) {
				var next = cell.neighbour(SIDES[i]); var other = planner.tile(next.x(), next.z());
				if (other != null && (other.mask() & 1 << ((i + 2) & 3)) != 0) queue.add(next);
			}
		}
		return eligible;
	}
	private static Set<String> neighbouringArchitectureSets(NetherMegaPlanner.Cell first, NetherMegaPlanner planner) {
		var zone = planner.architectureZone(first.x(), first.z()); Set<NetherMegaPlanner.Cell> reached = new HashSet<>();
		ArrayDeque<NetherMegaPlanner.Cell> queue = new ArrayDeque<>(); Set<String> result = new HashSet<>(); queue.add(first);
		while (!queue.isEmpty()) {
			var cell = queue.remove(); if (!reached.add(cell)) continue; var tile = planner.tile(cell.x(), cell.z()); if (tile == null) continue;
			for (int i = 0; i < SIDES.length; i++) if ((tile.mask() & 1 << i) != 0) {
				var next = cell.neighbour(SIDES[i]); var other = planner.tile(next.x(), next.z());
				if (other == null || (other.mask() & 1 << ((i + 2) & 3)) == 0) continue;
				var nextZone = planner.architectureZone(next.x(), next.z());
				if (Objects.equals(zone, nextZone)) queue.add(next);
				else if (nextZone != null) { String set = setForZone(next, nextZone, planner); if (set != null) result.add(set); }
			}
		}
		return result;
	}
	private static String setForZone(NetherMegaPlanner.Cell first, NetherMegaPlanner.Cell zone, NetherMegaPlanner planner) {
		Set<NetherMegaPlanner.Cell> reached = new HashSet<>(); ArrayDeque<NetherMegaPlanner.Cell> queue = new ArrayDeque<>(); queue.add(first);
		while (!queue.isEmpty()) {
			var cell = queue.remove(); if (!reached.add(cell) || !Objects.equals(zone, planner.architectureZone(cell.x(), cell.z()))) continue;
			var spec = planner.architecture(cell.x(), cell.z()); if (spec != null) return spec.set(); var tile = planner.tile(cell.x(), cell.z()); if (tile == null) continue;
			for (int i = 0; i < SIDES.length; i++) if ((tile.mask() & 1 << i) != 0) {
				var next = cell.neighbour(SIDES[i]); var other = planner.tile(next.x(), next.z());
				if (other != null && (other.mask() & 1 << ((i + 2) & 3)) != 0) queue.add(next);
			}
		}
		return null;
	}
	private static boolean nearPlanningBoundary(NetherMegaArchitecture.Spec spec, NetherMegaArchitecture.Settings settings) {
		int span = settings.planningRegionSectors() * 3, margin = settings.maxZoneSectors() * 3;
		int x = Math.floorMod(spec.districtX(), span), z = Math.floorMod(spec.districtZ(), span);
		return x < margin || z < margin || x >= span - margin || z >= span - margin;
	}
	private static int componentEligibleCount(NetherMegaPlanner.Cell first, NetherMegaPlanner planner) {
		var start = planner.tile(first.x(), first.z()); Set<NetherMegaPlanner.Cell> reached = new HashSet<>();
		ArrayDeque<NetherMegaPlanner.Cell> queue = new ArrayDeque<>(); queue.add(first); int eligible = 0;
		while (!queue.isEmpty()) {
			var cell = queue.remove(); if (!reached.add(cell)) continue; var tile = planner.tile(cell.x(), cell.z());
			if (tile == null || tile.low() != null || tile.floorY() != start.floorY() || !planner.sameBiomeInstance(first, cell)) continue;
			if (!tile.platform() && !tile.biome().equals("old_city")) eligible++;
			for (int i = 0; i < SIDES.length; i++) if ((tile.mask() & 1 << i) != 0) {
				var next = cell.neighbour(SIDES[i]); var other = planner.tile(next.x(), next.z());
				if (other != null && (other.mask() & 1 << ((i + 2) & 3)) != 0) queue.add(next);
			}
		}
		return eligible;
	}
	private record ZoneKey(int x, int z) {}
	private static final class ZoneSample {
		final NetherMegaArchitecture.Spec spec; final String biome; final int floor; final Set<NetherMegaPlanner.Cell> members = new HashSet<>();
		ZoneSample(NetherMegaArchitecture.Spec spec, String biome, int floor) { this.spec = spec; this.biome = biome; this.floor = floor; }
	}
	private static NetherMegaPlanner.Tile tile(int mask) { return new NetherMegaPlanner.Tile(mask, false, 46, null, "default", NetherMegaBiomes.Family.SMALL); }
	static Map<BlockPos, BlockState> blocks(StructureTemplate t) {
		Map<BlockPos, BlockState> map = new HashMap<>();
		for (var b : NetherMegaSupports.blocks(t, true)) map.put(b.pos(), b.state());
		return map;
	}
	private static int geometry() throws Exception {
		expect(NetherMegaWindows.slots("dead_end_small").size() == 8, "dead-end tip must not contain a window");
		int count = 0;
		for (String set : List.of("open_1", "open_2", "closed_1", "closed_2", "ribcage", "alley", "columns_1")) {
			for (int mask = 1; mask < 16; mask++) {
				var t = tile(mask); String module = t.template().getPath().replace("nether_megastructure/layout/", "");
				if (!module.equals("bridge_small") && set.equals("columns_1")) continue;
				for (int window = 0; window < (set.equals("closed_1") ? 9 : 1); window++) {
					var spec = new NetherMegaArchitecture.Spec(set, set, module, mask, -2, -1, "default", window);
					StructureTemplate raw = load(spec.template());
					var before = raw.save(new net.minecraft.nbt.CompoundTag());
					StructureTemplate designs = load(NetherMegaWindows.SOURCE);
					StructureTemplate baked = NetherMegaArchitectureGeometry.template(raw, spec, designs);
					var map = blocks(baked);
					expect(!map.isEmpty() && before.equals(raw.save(new net.minecraft.nbt.CompoundTag())), "mutated authored architecture");
					expect(map.equals(blocks(NetherMegaArchitectureGeometry.template(raw, NetherMegaArchitecture.Spec.load(spec.save()), designs))), "saved architecture changed");
					// All orientations stay inside the owner's nine chunks, including negative-world offsets.
					for (var origin : List.of(BlockPos.ZERO, new BlockPos(-144, 47, -288))) {
						Set<BlockPos> clipped = new HashSet<>();
						for (var p : map.keySet()) {
							expect(p.getX() >= 0 && p.getX() < 48 && p.getZ() >= 0 && p.getZ() < 48, "architecture escaped cell");
							BlockPos world = p.offset(origin); int chunkX = Math.floorDiv(world.getX(), 16), chunkZ = Math.floorDiv(world.getZ(), 16);
							expect(chunkX >= Math.floorDiv(origin.getX(), 16) && chunkX < Math.floorDiv(origin.getX(), 16) + 3
								&& chunkZ >= Math.floorDiv(origin.getZ(), 16) && chunkZ < Math.floorDiv(origin.getZ(), 16) + 3, "architecture chunk ownership");
							clipped.add(world);
						}
						expect(clipped.size() == map.size(), "overlapping transformed positions");
					}
					for (Direction d : SIDES) if ((mask & bit(d)) != 0) {
						for (int lane : new int[]{23, 24}) for (int depth = 0; depth < 3; depth++) for (int y = 1; y <= 2; y++) {
							int x = d == Direction.WEST ? depth : d == Direction.EAST ? 47 - depth : lane;
							int z = d == Direction.NORTH ? depth : d == Direction.SOUTH ? 47 - depth : lane;
							expect(map.getOrDefault(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState()).isAir(), "blocked architecture entrance " + spec);
						}
						for (int lane : new int[]{20, 27}) {
							int x = d == Direction.WEST ? 0 : d == Direction.EAST ? 47 : lane;
							int z = d == Direction.NORTH ? 0 : d == Direction.SOUTH ? 47 : lane;
							expect(!map.getOrDefault(new BlockPos(x, 0, z), Blocks.AIR.defaultBlockState()).isAir(), "misaligned rail " + spec + " " + d);
						}
					}
					if (set.equals("closed_1")) {
						var authored = blocks(designs); Rotation rotation = NetherMegaStructure.rotationForMask(mask, null);
						Set<BlockPos> touched = new HashSet<>();
						for (var slot : NetherMegaWindows.slots(module)) for (int y = 2; y <= 7; y++) for (int z = 0; z < 6; z++) {
							BlockState expected = window == 8 ? Blocks.NETHER_BRICKS.defaultBlockState()
								: authored.getOrDefault(new BlockPos(slot.sourceX(), y, window * 6 + z), Blocks.AIR.defaultBlockState());
							BlockPos p = NetherMegaStructure.rotateCellOrigin(slot.position(z, y), rotation);
							expect(touched.add(p), "overlapping facade slots " + spec);
							expect(expected.rotate(slot.rotation()).rotate(rotation).equals(map.get(p)), "window/state rotation mismatch " + spec + " " + slot);
						}
						var undecorated = blocks(NetherMegaArchitectureGeometry.template(raw,
							new NetherMegaArchitecture.Spec(set, "raw", module, mask, -2, -1, "default", window)));
						for (var b : undecorated.entrySet()) if (!touched.contains(b.getKey()))
							expect(b.getValue().equals(map.get(b.getKey())), "window damaged frame/roof");
					}
					count++;
				}
			}
		}
		count+=stairsGeometry();
		expect(count == 268, "incomplete architecture catalog/rotation coverage");
		ruins();
		alleyTrees();
		return count;
	}
	private static int stairsGeometry() throws Exception {
		var stairsId=NetherMegaStructure.templateForMask(5,true);
		StructureTemplate layout=load(stairsId), designs=load(NetherMegaWindows.SOURCE);
		Map<BlockPos,BlockState> authoredWindows=blocks(designs); int count=0;
		for(Direction low:SIDES) {
			int mask=bit(low)|bit(low.getOpposite()); Rotation rotation=NetherMegaStructure.rotationForMask(mask,low);
			for(String set:List.of("open_1","open_2","closed_1","closed_2","ribcage","alley"))
				for(int window=0;window<(set.equals("closed_1")?9:1);window++) {
					var spec=new NetherMegaArchitecture.Spec(set,set,"stairs_small",mask,3,4,"default",window,7,8,9,
						false,false,0,0,0,"",low);
					StructureTemplate raw=load(spec.template()); var before=raw.save(new net.minecraft.nbt.CompoundTag());
					StructureTemplate baked=NetherMegaArchitectureGeometry.template(raw,spec,designs); Map<BlockPos,BlockState> map=blocks(baked);
					expect(!map.isEmpty() && before.equals(raw.save(new net.minecraft.nbt.CompoundTag())),"mutated authored stairs "+spec);
					expect(map.equals(blocks(NetherMegaArchitectureGeometry.template(raw,NetherMegaArchitecture.Spec.load(spec.save()),designs))),"saved stair orientation/window changed");
					for(BlockPos p:map.keySet()) expect(p.getX()>=0&&p.getX()<48&&p.getZ()>=0&&p.getZ()<48,"stair architecture escaped its cell "+spec);
					Map<BlockPos,BlockState> assembly=blocks(NetherMegaAssembly.template(AssemblyChecks::template,new NetherMegaAssembly.Spec(spec,0,List.of())));
					BlockPos origin=NetherMegaStructure.placementFor(stairsId,rotation,0,0,0);
					for(var b:NetherMegaSupports.solidBlocks(layout)) {
						BlockPos p=net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(b.pos(),
							net.minecraft.world.level.block.Mirror.NONE,rotation,BlockPos.ZERO).offset(origin);
						expect(!assembly.getOrDefault(p,Blocks.AIR.defaultBlockState()).isAir(),"stair architecture opened a hole in a walking step "+spec+" at "+p);
					}
					for(int z:new int[]{0,1,2,45,46,47}) for(int x:new int[]{2,3}) {
						int top=topAt(layout,x,z);
						for(int head=1;head<=2;head++) {
							BlockPos p=NetherMegaStructure.rotateCellOrigin(new BlockPos(x+21,top+head,z),rotation);
							expect(assembly.getOrDefault(p,Blocks.AIR.defaultBlockState()).isAir(),"blocked stair entrance/headroom "+spec+" at "+p);
						}
					}
					if(set.equals("closed_1")) for(var slot:NetherMegaWindows.slots("stairs_small")) for(int y=2;y<=7;y++) for(int along=0;along<6;along++) {
						BlockState expected=window==8?Blocks.NETHER_BRICKS.defaultBlockState():authoredWindows.getOrDefault(new BlockPos(slot.sourceX(),y,window*6+along),Blocks.AIR.defaultBlockState());
						BlockPos flat=slot.position(along,y), target=NetherMegaStructure.rotateCellOrigin(flat.above(NetherMegaWindows.stairRise(flat.getZ())),rotation);
						expect(expected.rotate(slot.rotation()).rotate(rotation).equals(map.get(target)),"sloped closed_1 window mismatch "+spec+" at "+target);
					}
					count++;
				}
		}
		return count;
	}
	private static int topAt(StructureTemplate layout,int x,int z) {
		int top=Integer.MIN_VALUE;
		for(var b:NetherMegaSupports.solidBlocks(layout)) if(b.pos().getX()==x&&b.pos().getZ()==z) top=Math.max(top,b.pos().getY());
		if(top==Integer.MIN_VALUE) throw new IllegalStateException("Missing stair floor at "+x+","+z);
		return top;
	}
	private static void ruins() throws Exception {
		String module = "bridge_small"; int mask = 5;
		StructureTemplate layout = load(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID,
			"nether_megastructure/layout/" + module));
		StructureTemplate rawArchitecture = load(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID,
			"nether_megastructure/architecture/" + module + "/open_1"));
		StructureTemplate architecture = NetherMegaArchitectureGeometry.template(rawArchitecture,
			new NetherMegaArchitecture.Spec("open_1", "open_1", module, mask, 0, 0, "default", 0));
		var low = new NetherMegaArchitecture.Spec("open_1", "open_1", module, mask, 0, 0, "default", 0,
			0, 0, 1, true, true, .25, 0x12345678L);
		var high = new NetherMegaArchitecture.Spec("open_1", "open_1", module, mask, 0, 0, "default", 0,
			0, 0, 1, true, true, 1, 0x12345678L);
		var lowLayout = NetherMegaRuins.template(layout, low, NetherMegaRuins.Layer.LAYOUT);
		var highLayout = NetherMegaRuins.template(layout, high, NetherMegaRuins.Layer.LAYOUT);
		var highArchitecture = NetherMegaRuins.template(architecture, high, NetherMegaRuins.Layer.ARCHITECTURE);
		int sourceLayout = solidCount(layout), lowCount = solidCount(lowLayout), highCount = solidCount(highLayout);
		expect(lowCount < sourceLayout && highCount <= lowCount, "layout ruin severity did not remove progressively more coherent geometry");
		expect(solidCount(highArchitecture) < solidCount(architecture), "architecture was not procedurally ruined");
		expect(lowLayout.getSize().equals(layout.getSize()) && highArchitecture.getSize().equals(architecture.getSize()), "ruin changed template bounds");
		expect(blocks(highLayout).equals(blocks(NetherMegaRuins.template(layout, NetherMegaArchitecture.Spec.load(high.save()), NetherMegaRuins.Layer.LAYOUT))),
			"saved procedural ruin changed geometry");
		var original = blocks(layout); var ruined = blocks(highLayout); int depth = layout.getSize().getZ();
		for (var entry : original.entrySet()) if (entry.getKey().getZ() < 2 || entry.getKey().getZ() >= depth - 2)
			expect(entry.getValue().equals(ruined.get(entry.getKey())), "layout ruin damaged a connection seam");
		var supported = new NetherMegaArchitecture.Spec("open_1", "open_1", module, mask, 0, 0, "default", 0,
			0, 0, 1, true, true, 1, 0x23456789L, 0,
			"nether_megastructure/base/pillars_3/pillars_3");
		var supportedLayout = blocks(NetherMegaRuins.template(layout, supported, NetherMegaRuins.Layer.LAYOUT));
		var footprint = NetherMegaRuins.supportFootprint(supported); int supportedContacts = 0;
		for (var entry : original.entrySet()) {
			BlockPos cell = NetherMegaRuins.cellPosition(entry.getKey(), supported, NetherMegaRuins.Layer.LAYOUT);
			if (cell.getY() == 0 && footprint.contains(cell.atY(0))) {
				expect(entry.getValue().equals(supportedLayout.get(entry.getKey())), "ruin cut a floor block directly above its selected support");
				supportedContacts++;
			}
		}
		expect(supportedContacts > 0, "support-contact ruin protection was not exercised");
		assertSharedNorthSeam(layout, module, NetherMegaRuins.Layer.LAYOUT);
		assertSharedNorthSeam(architecture, module, NetherMegaRuins.Layer.ARCHITECTURE);
		System.out.println("Procedural ruins: layout blocks " + sourceLayout + " -> " + lowCount + "/" + highCount
			+ ", architecture " + solidCount(architecture) + " -> " + solidCount(highArchitecture)
			+ "; protected support contacts=" + supportedContacts + ", paired layout/architecture seams.");
	}
	private static void assertSharedNorthSeam(StructureTemplate source, String module, NetherMegaRuins.Layer layer) {
		var original = blocks(source); int farZ = source.getSize().getZ() - 1; boolean exercised = false;
		for (long seed = 1; seed <= 256 && !exercised; seed++) {
			var south = new NetherMegaArchitecture.Spec("open_1", "open_1", module, 5, 0, 0, "default", 0,
				0, 0, seed, true, true, NetherMegaRuins.level(seed, 0, 0), seed, 1, "");
			var north = new NetherMegaArchitecture.Spec("open_1", "open_1", module, 5, 0, 0, "default", 0,
				0, -1, seed, true, true, NetherMegaRuins.level(seed, 0, -1), seed, 4, "");
			var southRuined = blocks(NetherMegaRuins.template(source, south, layer));
			var northRuined = blocks(NetherMegaRuins.template(source, north, layer));
			int comparable = 0, removed = 0;
			for (var entry : original.entrySet()) if (entry.getKey().getZ() == 0) {
				BlockPos opposite = new BlockPos(entry.getKey().getX(), entry.getKey().getY(), farZ);
				if (!entry.getValue().equals(original.get(opposite))) continue;
				boolean first = southRuined.containsKey(entry.getKey()), second = northRuined.containsKey(opposite);
				expect(first == second, layer + " ruin formed an abrupt north/south seam at " + entry.getKey());
				comparable++; if (!first) removed++;
			}
			expect(comparable > 0, layer + " template has no comparable north/south seam blocks");
			exercised = removed > 0;
		}
		expect(exercised, layer + " shared seam erosion was never exercised");
	}
	private static int solidCount(StructureTemplate template) {
		return (int) NetherMegaSupports.blocks(template, true).stream().filter(b -> !b.state().isAir()).count();
	}
	private static void alleyTrees() throws Exception {
		String module = "bridge_small"; int mask = 5;
		var raw = load(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID,
			"nether_megastructure/architecture/" + module + "/alley"));
		var undecorated = blocks(NetherMegaArchitectureGeometry.template(raw,
			new NetherMegaArchitecture.Spec("alley", "raw", module, mask, 0, 0, "default", 0)));
		Set<BlockPos> original = new HashSet<>();
		undecorated.forEach((p, state) -> { if (state.is(Blocks.NETHER_WART_BLOCK)) original.add(p); });
		int trees = components(original), extras = 0, trials = 800;
		expect(trees > 0, "alley contains no wart trees");
		for (int i = 0; i < trials; i++) {
			var spec = new NetherMegaArchitecture.Spec("alley", "alley", module, mask, 0, 0, "default", 0, i, -i, i * 0x9E3779B97F4A7C15L);
			var decorated = blocks(NetherMegaArchitectureGeometry.template(raw, spec));
			Set<BlockPos> wart = new HashSet<>(); decorated.forEach((p, state) -> { if (state.is(Blocks.NETHER_WART_BLOCK)) wart.add(p); });
			int added = wart.size() - original.size(); expect(added >= 0 && added <= trees, "alley added more than one wart per tree");
			for (BlockPos p : wart) if (!original.contains(p))
				expect(Arrays.stream(Direction.values()).anyMatch(d -> original.contains(p.relative(d))), "alley wart is not adjacent to its tree");
			extras += added;
		}
		expect(Math.abs(extras / (double) (trials * trees) - .5) < .035, "alley wart chance is not 50%");
		System.out.println("Alley wart additions=" + extras + "/" + (trials * trees) + " across " + trees + " trees per bridge sample.");
	}
	private static int components(Set<BlockPos> blocks) {
		Set<BlockPos> unseen = new HashSet<>(blocks); int result = 0;
		while (!unseen.isEmpty()) {
			result++; ArrayDeque<BlockPos> queue = new ArrayDeque<>(); queue.add(unseen.iterator().next());
			while (!queue.isEmpty()) { BlockPos p = queue.remove(); if (!unseen.remove(p)) continue;
				for (Direction d : Direction.values()) if (unseen.contains(p.relative(d))) queue.add(p.relative(d)); }
		}
		return result;
	}
}
