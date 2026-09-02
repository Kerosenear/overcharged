package name.modid;

import com.mojang.serialization.Dynamic;
import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.PrimaryLevelData;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import java.util.*;

/** Regression checks against Minecraft's real NBT, rotations and chunk clipping. */
public final class WorldGenerationChecks {
	static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
	private static final Map<ResourceLocation, StructureTemplate> TEMPLATES = new HashMap<>();
	private static int variants, pairs, supports;
	private static final List<Picture> PICTURES = new ArrayList<>();

	public static void main(String[] args) throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		NetherPistonChecks.run();
		if (args.length>0 && args[0].equals("room-expansion")) { AncientMudChecks.run(); checkSolids(); NetherRoomExpansionChecks.run(); CrystalTowerChecks.run(); AssemblyChecks.run(); LootRemnantChecks.run(); return; }
		if (args.length > 0 && args[0].equals("piston")) { CrystalTowerChecks.run(); return; }
		NetherCrystalChecks.run();
		if (args.length > 0 && args[0].equals("crystal")) return;
		if (args.length > 0 && args[0].equals("crystal-towers")) {
			CrystalTowerChecks.run(); AssemblyChecks.run(); RoomRevisionChecks.run(); LootRemnantChecks.run(); return;
		}
		if (args.length > 0 && args[0].equals("map")) {
			BiomeChecks.render(BiomeChecks.config(), args.length > 1 ? Long.parseLong(args[1]) : 1,
				args.length > 2 ? Integer.parseInt(args[2]) : 96, args.length > 3 ? Integer.parseInt(args[3]) : 3); return;
		}
		if (args.length > 0 && args[0].equals("revisions")) { RoomRevisionChecks.run(); return; }
		if (args.length > 0 && args[0].equals("architecture")) { ArchitectureChecks.run(); return; }
		if (args.length > 0 && args[0].equals("loot")) { LootRemnantChecks.run(); exportLootSmoke(); exportThickLootSmoke(); return; }
		if (args.length > 0 && args[0].equals("joints")) { RoomJointAtlas.render(); return; }
		if (args.length > 0 && args[0].equals("assemblies")) { checkSolids(); ArchitectureChecks.run(); AssemblyChecks.run(); DecorChecks.run(); exportAssemblySmoke(); return; }
		checkCreativeDefaults();
		checkBedrockProtection();
		List<Variant> canonical = new ArrayList<>();
		for (BlockPos origin : List.of(BlockPos.ZERO, new BlockPos(-144, 0, -144), new BlockPos(96, 0, 96))) {
			for (int floor : new int[]{46, 58}) {
				for (int mask = 1; mask < 16; mask++) {
					var v = checkVariant(mask, null, origin.offset(0, floor, 0));
					if (origin.equals(BlockPos.ZERO)) canonical.add(v);
				}
				for (Direction low : SIDES) {
					var v = checkVariant(bit(low) | bit(low.getOpposite()), low, origin.offset(0, floor, 0));
					if (origin.equals(BlockPos.ZERO)) canonical.add(v);
				}
			}
		}
		for (Variant a : canonical) for (Variant b : canonical) for (Direction side : SIDES) {
			if ((a.mask & bit(side)) == 0 || (b.mask & bit(side.getOpposite())) == 0 || a.height(side) != b.height(side.getOpposite())) continue;
			expect(a.edges.get(side).equals(b.edges.get(side.getOpposite())), "paired seam " + a.label + " / " + b.label);
			pairs++;
		}
		for (Variant v : canonical) {
			for (String family : List.of("pillars_2", "pillars_3", "pillars_7", "pillars_8")) {
				var spec = new NetherMegaSupports.Spec(v.mask, v.low, v.floor, false, -1, false, family.equals("pillars_7"), family.equals("pillars_3"));
				checkSupport(spec, NetherMegaPlanner.base(family + "/" + family));
			}
			checkSupport(new NetherMegaSupports.Spec(v.mask, v.low, v.floor, false, -1, false, false, false),
				NetherMegaPlanner.base("pillars_3/pillars_3"));
		}
		checkSolids();
		checkLegacy();
		CrackChecks.run();
		PlannerChecks.run();
		BiomeChecks.run();
		PlatformSpacingChecks.run();
		ArchitectureChecks.run();
		DecorChecks.run();
		AssemblyChecks.run();
		NetherRoomExpansionChecks.run();
		CrystalTowerChecks.run();
		LootRemnantChecks.run();
		RoomJointAtlas.render();
		NetherHeightChecks.run();
		exportSmokeExpectations(false);
		exportSmokeExpectations(true);
		exportBiomeSmoke();
		exportPipesSmoke();
		exportAssemblySmoke();
		exportLootSmoke();
		exportThickLootSmoke();
		exportOldCitySmoke();
		exportArchitectureSmoke("closed_1");
		exportArchitectureSmoke("alley");
		renderAtlas();
		System.out.println("PASS: " + variants + " floor placements, " + pairs + " paired seams, " + supports
			+ " foundation assemblies; saved specs, clipping, rotated states, bedrock and creative defaults.");
	}

	static StructureTemplate load(ResourceLocation id) throws Exception {
		StructureTemplate template = TEMPLATES.get(id);
		if (template == null) {
			try (InputStream stream = WorldGenerationChecks.class.getResourceAsStream("/data/overcharged/structure/" + id.getPath() + ".nbt")) {
				if (stream == null) throw new AssertionError("Missing template " + id);
				template = new StructureTemplate();
				template.load(BuiltInRegistries.BLOCK.asLookup(), NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap()));
			}
			TEMPLATES.put(id, template);
		}
		return template;
	}

	private static Variant checkVariant(int mask, Direction low, BlockPos cell) throws Exception {
		ResourceLocation id = NetherMegaStructure.templateForMask(mask, low != null);
		expect(id.getPath().contains("/layout/") && id.getPath().endsWith("_small") && !id.getPath().contains("extra"), "fresh template " + id);
		StructureTemplate template = load(id);
		Rotation rotation = NetherMegaStructure.rotationForMask(mask, low);
		BlockPos placement = NetherMegaStructure.placementFor(id, rotation, cell.getX(), cell.getZ(), cell.getY());
		String label = id.getPath().substring(id.getPath().lastIndexOf('/') + 1) + " mask=" + mask + " low=" + low;
		var settings = new StructurePlaceSettings().setRotation(rotation);
		Map<BlockPos, BlockState> blocks = placed(template, placement, settings);
		expect(!blocks.isEmpty(), "empty " + label);
		for (BlockPos p : blocks.keySet()) expect(p.getX() >= cell.getX() && p.getX() < cell.getX() + 48
			&& p.getZ() >= cell.getZ() && p.getZ() < cell.getZ() + 48, "outside cell " + label);
		Map<Direction, Set<FaceBlock>> edges = new EnumMap<>(Direction.class);
		Variant v = new Variant(label, mask, low, cell.getY(), edges);
		for (Direction side : SIDES) {
			Set<FaceBlock> actual = new HashSet<>(), expected = new HashSet<>();
			for (BlockPos p : blocks.keySet()) {
				int x = p.getX() - cell.getX(), z = p.getZ() - cell.getZ();
				if (onFace(side, x, z)) actual.add(new FaceBlock(side.getAxis() == Direction.Axis.X ? z : x, p.getY()));
			}
			if ((mask & bit(side)) != 0) for (int lane = 21; lane <= 26; lane++) for (int y = 0; y < 2; y++)
				expected.add(new FaceBlock(lane, v.height(side) + y));
			edges.put(side, actual);
			expect(actual.equals(expected), "port " + side + " " + label + " expected=" + expected + " actual=" + actual);
		}
		checkClipping(template, placement, rotation, cell.atY(0), blocks);
		if (cell.equals(new BlockPos(0, 46, 0))) PICTURES.add(new Picture(label, Map.copyOf(blocks), Map.of()));
		variants++;
		return v;
	}

	private static void checkSupport(NetherMegaSupports.Spec spec, ResourceLocation id) throws Exception {
		expect(spec.equals(NetherMegaSupports.Spec.load(spec.save())), "new spec save/load " + spec);
		StructureTemplate parent = load(spec.module()), source = load(id);
		if (spec.platform() && spec.solidMask() > 0 && id.equals(NetherMegaSolids.FULL))
			source = NetherMegaSolids.template(source, load(NetherMegaSolids.PATTERN), spec.solidMask());
		Rotation rotation = spec.platform() ? Rotation.NONE : NetherMegaStructure.rotationForMask(spec.mask(), spec.low());
		BlockPos parentOrigin = NetherMegaStructure.placementFor(spec.module(), rotation, 0, 0, spec.floorY());
		Map<BlockPos, BlockState> floorBlocks = placed(parent, parentOrigin, new StructurePlaceSettings().setRotation(rotation));
		Map<BlockPos, Integer> underside = new HashMap<>();
		floorBlocks.keySet().forEach(p -> underside.merge(p.atY(0), p.getY(), Math::min));
		StructureTemplate assembly = NetherMegaSupports.buildTemplate(parent, source, spec);
		boolean expanded = assembly.getSize().getX() == 50;
		BlockPos baseOrigin = expanded ? new BlockPos(-1,0,-1) : BlockPos.ZERO;
		Map<BlockPos, BlockState> blocks = placed(assembly, baseOrigin, new StructurePlaceSettings());
		expect(!blocks.isEmpty(), "empty assembly " + id);
		for (BlockPos p : blocks.keySet()) {
			Integer y = underside.get(p.atY(0));
			expect(p.getX() >= (expanded ? -1 : 0) && p.getX() < (expanded ? 49 : 48) && p.getZ() >= (expanded ? -1 : 0) && p.getZ() < (expanded ? 49 : 48) && p.getY() >= 0, "foundation outside permitted envelope");
		expect(y == null ? p.getY() < spec.floorY() + (expanded ? 2 : spec.low() == null ? 0 : 12) : p.getY() < y, "foundation pierces floor " + spec + " at " + p);
		}
		var stations = NetherMegaSupports.foundationStations(spec, source.getSize().getX(), source.getSize().getZ());
		expect(stations.size() == (spec.platform() ? 1 : Integer.bitCount(spec.mask()) * (spec.densePillars7() || spec.densePillars3() ? 2 : 1)), "foundation copy count");
		Set<BlockPos> caps = new HashSet<>();
		int top = expanded ? 46 : source.getSize().getY() - 1;
		for (var station : stations) {
			// filterBlocks is the vanilla position AND block-state rotation oracle.
			var oriented = placed(source, station.origin(), new StructurePlaceSettings().setRotation(station.rotation()));
			int capY = oriented.keySet().stream().filter(p -> p.getY() == top && underside.containsKey(p.atY(0)))
				.mapToInt(p -> underside.get(p.atY(0)) - 1).min().orElseThrow();
			int bottom = capY - top;
			for (var entry : oriented.entrySet()) {
				BlockPos local = entry.getKey(), target = local.offset(0, bottom, 0);
				if (target.getY() >= 0 && !(expanded && underside.containsKey(target.atY(0)) && target.getY()>=underside.get(target.atY(0)))) expect(entry.getValue().equals(blocks.get(target)), "rotated foundation state " + id + " " + target);
				if (local.getY() == top) {
					boolean unique = caps.add(local.atY(0));
					expect(unique || spec.densePillars7() && local.getX() >= 21 && local.getX() <= 26 && local.getZ() >= 21 && local.getZ() <= 26,
						"overlapping capitals outside shared junction");
					Integer floor = underside.get(local.atY(0));
					if (floor != null) for (int y = capY; y < floor; y++)
						expect(blocks.containsKey(local.atY(y)), "floating foundation cap " + spec);
				}
				if (local.getY() == 0 && bottom > 0) for (int y = 0; y < bottom; y++)
					expect(blocks.containsKey(local.atY(y)), "unextended upper-floor foundation");
			}
		}
		expect(blocks.keySet().stream().anyMatch(p -> p.getY() == 0), "foundation does not reach bedrock");
		if (spec.densePillars7()) {
			// Straight dense rows have no holes between adjacent 12-block capitals,
			// including at the first and last block of the cell.
			for (var entry : underside.entrySet()) {
				if (spec.mask() == 5 || spec.mask() == 10 || Integer.bitCount(spec.mask()) == 1)
					expect(blocks.containsKey(entry.getKey().atY(entry.getValue() - 1)), "gap in dense P7 row " + spec);
			}
		}
		checkClipping(assembly, baseOrigin, Rotation.NONE, BlockPos.ZERO, blocks);
		if (spec.floorY() == 46 && spec.low() == null && (spec.platform() || spec.mask() == 3 || spec.mask() == 5))
			PICTURES.add(new Picture(id.getPath().substring(id.getPath().lastIndexOf('/') + 1) + " mask=" + (spec.platform() ? spec.solidMask() : spec.mask()),
				floorBlocks, blocks));
		supports++;
	}

	private static void checkSolids() throws Exception {
		var platform = placed(load(NetherMegaStructure.PLATFORM), new BlockPos(0, 46, 0), new StructurePlaceSettings());
		expect(platform.size() == 48 * 48 * 2, "platform must fill entire cell");
		var full = load(NetherMegaSolids.FULL); var pattern = load(NetherMegaSolids.PATTERN);
		expect(full.getSize().equals(new net.minecraft.core.Vec3i(48, 47, 48)), "solid_full dimensions");
		expect(pattern.getSize().equals(new net.minecraft.core.Vec3i(48, 47, 2)), "solid pattern dimensions");
		for (int mask = 1; mask < 16; mask++) {
			checkSupport(new NetherMegaSupports.Spec(15, null, 46, true, mask, false), PlannerChecks.solidId(mask));
			var composite = placed(NetherMegaSolids.template(full, pattern, mask),new BlockPos(-1,0,-1),new StructurePlaceSettings());
			expect(composite.keySet().stream().allMatch(p -> p.getX() >= -1 && p.getZ() >= -1 && p.getX() <= 48 && p.getZ() <= 48), "solid pattern exceeds one-block overhang");
			Map<BlockPos, BlockState> expectedComposite = ArchitectureChecks.blocks(full);
			for (int side = 0; side < SIDES.length; side++) {
				if ((mask & 1 << side) != 0) continue;
				Rotation r = NetherMegaStructure.rotationForPorts(1, 1 << side);
				for (int x = 0; x < 48; x++) for (int y = 2; y < 49; y++) for (int z = -1; z < 1; z++)
					expectedComposite.remove(NetherMegaStructure.rotateCellOrigin(new BlockPos(x, y, z), r));
				for (var block : NetherMegaSupports.blocks(pattern, true)) {
					BlockPos p = NetherMegaStructure.rotateCellOrigin(block.pos().offset(0,2,-1), r);
					if (block.state().isAir()) expectedComposite.remove(p);
					else {
						BlockState state = block.state().rotate(r);
						expectedComposite.put(p, state);
					}
				}
			}
			for (int side = 0; side < 4; side++) if ((mask & 1 << side) != 0)
				for (int y = 0; y < 47; y++) for (int along = 0; along < 48; along++) {
					BlockPos p = NetherMegaStructure.rotateCellOrigin(new BlockPos(along, y, 0), NetherMegaStructure.rotationForPorts(1, 1 << side));
					expectedComposite.put(p, Blocks.NETHER_BRICKS.defaultBlockState());
					expect(composite.containsKey(p), "open seam in a connected solid face");
				}
			expect(expectedComposite.equals(composite), "solid pattern/state mismatch mask=" + mask + " sizes="+expectedComposite.size()+"/"+composite.size()+" first="+expectedComposite.entrySet().stream().filter(e -> !e.getValue().equals(composite.get(e.getKey()))).limit(3).toList());
			for (int side : new int[]{1,2}) if ((mask & 1 << side) == 0) {
				var strip = NetherMegaSolids.overflow(NetherMegaSolids.template(full,pattern,mask),side);
				var origin = side == 1 ? new BlockPos(48,0,0) : new BlockPos(0,0,48);
				var actualStrip = placed(strip,origin,new StructurePlaceSettings());
				Map<BlockPos,BlockState> expectedStrip = new HashMap<>();
				composite.forEach((p,state) -> { if (side == 1 ? p.getX()==48 : p.getZ()==48) expectedStrip.put(p,state); });
				expect(actualStrip.equals(expectedStrip),"receiving-sector facade differs from source side "+side);
				checkClipping(strip,origin,Rotation.NONE,BlockPos.ZERO,actualStrip);
			}
			// Independent radial oracle away from corners: the outside relief on
			// each exposed face must match the authored north face, including holes.
			for (int side = 0; side < 4; side++) if ((mask & 1 << side) == 0) {
				var authored = ArchitectureChecks.blocks(pattern);
				for (int along = 3; along < 45; along++) for (int y = 0; y < 47; y++) {
					BlockPos target = switch (side) { case 0 -> new BlockPos(along, y+2, -1); case 1 -> new BlockPos(48, y+2, along);
						case 2 -> new BlockPos(47 - along, y+2, 48); default -> new BlockPos(-1, y+2, 47 - along); };
					if(y+2<47) expect(composite.get(target.relative(SIDES[side].getOpposite(),2)).is(Blocks.NETHER_BRICKS), "pattern cut deeper than one core block");
					var sourceState = authored.get(new BlockPos(along, y, 0)); var actual = composite.get(target);
					expect((sourceState == null) == (actual == null), "solid relief hole filled on side " + side + " at " + target);
					if (actual != null && actual.is(Blocks.NETHER_BRICK_STAIRS))
						expect(actual.getValue(net.minecraft.world.level.block.StairBlock.FACING) == SIDES[(side + 2) % 4], "solid stairs are not inward-facing");
				}
			}
		}
		for (String family : List.of("pillars_4", "pillars_6"))
			checkSupport(new NetherMegaSupports.Spec(15, null, 46, true, 0, false), NetherMegaPlanner.base(family + "/" + family));
	}

	private static void checkLegacy() throws Exception {
		var oldP7 = new NetherMegaSupports.Spec(5, null, 46, false, -1, false);
		expect(oldP7.save().getInt("Version") == 2 && !NetherMegaSupports.Spec.load(oldP7.save()).densePillars7(), "v2 P7 must retain sparse spacing");
		checkSupport(oldP7, NetherMegaPlanner.base("pillars_7/pillars_7"));
		for (int mask = 1; mask < 16; mask++) {
			var oldP3 = new NetherMegaSupports.Spec(mask, null, 46, false, -1, false, false);
			expect(oldP3.save().getInt("Version") == 3 && !NetherMegaSupports.Spec.load(oldP3.save()).densePillars3(), "v3 P3 must retain one copy per arm");
			checkSupport(oldP3, NetherMegaPlanner.base("pillars_3/pillars_3"));
			expect(NetherMegaSupports.densePillars3Stations(mask, 5, 5).size() == NetherMegaSupports.denseStations(mask, 6, 12).size(), "3/7 count must not depend on module type");
		}
		for (int mask : new int[]{1, 3, 5, 7, 15}) {
			var spec = new NetherMegaSupports.Spec(mask, null, 46);
			expect(spec.equals(NetherMegaSupports.Spec.load(spec.save())) && !spec.save().contains("Version"), "legacy spec format");
			var source = load(ResourceLocation.fromNamespaceAndPath("overcharged", "nether_megastructure/test_structure/pillars_1"));
			var assembly = NetherMegaSupports.buildTemplate(load(spec.module()), source, spec);
			expect(!NetherMegaSupports.solidBlocks(assembly).isEmpty(), "legacy assembly load");
		}
	}

	static Map<BlockPos, BlockState> placed(StructureTemplate template, BlockPos origin, StructurePlaceSettings settings) {
		Map<BlockPos, BlockState> blocks = new HashMap<>();
		for (var type : NetherMegaSupports.solidBlocks(template).stream().map(b -> b.state().getBlock()).distinct().toList())
			for (var info : template.filterBlocks(origin, settings, type)) blocks.put(info.pos(), info.state());
		return blocks;
	}
	static void checkClipping(StructureTemplate template, BlockPos origin, Rotation rotation, BlockPos cell, Map<BlockPos, BlockState> all) {
		Map<BlockPos, BlockState> clipped = new HashMap<>();
		var bounds = template.getBoundingBox(new StructurePlaceSettings().setRotation(rotation),origin);
		for (int x = Math.floorDiv(bounds.minX(),16)*16; x <= bounds.maxX(); x += 16) for (int z = Math.floorDiv(bounds.minZ(),16)*16; z <= bounds.maxZ(); z += 16) {
			var settings = new StructurePlaceSettings().setRotation(rotation).setBoundingBox(new BoundingBox(
				x, 0, z, x + 15, 255, z + 15));
			clipped.putAll(placed(template, origin, settings));
		}
		expect(clipped.equals(all), "chunk clipping lost blocks/states");
	}

	private static void exportSmokeExpectations(boolean solidSample) throws Exception {
		var config = BiomeChecks.config();
		var planner = new NetherMegaPlanner(1, config);
		int chosenX = 0, chosenZ = 0, score = -1;
		int radius = solidSample ? 32 : 8; // Spacing deliberately makes multi-shape clusters rarer.
		for (int sx = -radius; sx <= radius; sx++) for (int sz = -radius; sz <= radius; sz++) {
			boolean stair = false, upperSupport = false; int platforms = 0;
			Set<Integer> solids = new HashSet<>();
			for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				var t = planner.tile(sx * 3 + x, sz * 3 + z);
				if (t == null) continue;
				stair |= t.low() != null && planner.foundation(sx * 3 + x, sz * 3 + z) != null;
				upperSupport |= t.floorY() == 58 && planner.foundation(sx * 3 + x, sz * 3 + z) != null;
				if (t.platform()) platforms++;
				var f = planner.foundation(sx * 3 + x, sz * 3 + z);
				if (f != null && f.template().equals(NetherMegaSolids.FULL) && f.solidMask() > 0) solids.add(f.solidMask());
			}
			int candidate = (solidSample ? solids.size() * 100 : (stair ? 100 : 0) + (upperSupport ? 100 : 0) + Math.min(1, platforms) * 100) - Math.abs(sx) - Math.abs(sz);
			if (candidate > score) { score = candidate; chosenX = sx; chosenZ = sz; }
		}
		expect(score > (solidSample ? 200 : 270), "no sufficiently varied smoke sample");
		exportSector(planner, config, chosenX, chosenZ, solidSample ? "smoke-solids-expected.nbt" : "smoke-expected.nbt", !solidSample, solidSample, false);
	}
	private static void exportBiomeSmoke() throws Exception {
		var config = BiomeChecks.config(); var planner = new NetherMegaPlanner(1, config);
		int px = 0, pz = 0, nx = 0, nz = 0, best = Integer.MAX_VALUE;
		for (int z = -48; z <= 48; z++) for (int x = -48; x <= 48; x++) {
			if (!planner.biome(x, z).equals("pathways")) continue;
			for (Direction side : SIDES) {
				int xx = x + side.getStepX(), zz = z + side.getStepZ();
				if (!planner.biome(xx, zz).equals("default") || NetherMegaStructure.isEmptySector(1, xx, zz, config.layout())) continue;
				int distance = Math.abs(x) + Math.abs(z);
				if (distance < best) { best = distance; px = x; pz = z; nx = xx; nz = zz; }
			}
		}
		expect(best < Integer.MAX_VALUE, "no biome smoke boundary");
		exportSector(planner, config, px, pz, "smoke-pathways-expected.nbt", false, false, true);
		exportSector(planner, config, nx, nz, "smoke-biome-boundary-expected.nbt", false, false, false);
	}
	private static void exportOldCitySmoke() throws Exception {
		var config = BiomeChecks.config(); var planner = new NetherMegaPlanner(1, config);
		int chosenX = 0, chosenZ = 0, best = -1;
		for (int sz = -32; sz <= 32; sz++) for (int sx = -32; sx <= 32; sx++) {
			if (!planner.biome(sx, sz).equals("old_city")) continue;
			int decor = 0;
			for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				int tx = sx * 3 + x, tz = sz * 3 + z; var tile = planner.tile(tx, tz); if (tile == null) continue;
				decor += NetherMegaDecor.placements(1, planner, tx, tz, tile, null, config.decor()).size();
			}
			int score = decor * 100 - Math.abs(sx) - Math.abs(sz);
			if (score > best) { best = score; chosenX = sx; chosenZ = sz; }
		}
		expect(best >= 400, "no decorated old_city smoke sector");
		exportSector(planner, config, chosenX, chosenZ, "smoke-old-city-expected.nbt", false, false, false);
	}
	private static void exportPipesSmoke() throws Exception {
		var config = BiomeChecks.config(); var planner = new NetherMegaPlanner(1, config);
		int chosenX = 0, chosenZ = 0, best = Integer.MAX_VALUE;
		for (int z = -64; z <= 64; z++) for (int x = -64; x <= 64; x++) {
			if (!planner.biome(x, z).equals("pipes")) continue;
			int distance = Math.abs(x) + Math.abs(z);
			if (distance < best) { best = distance; chosenX = x; chosenZ = z; }
		}
		expect(best < Integer.MAX_VALUE, "no pipes smoke sector");
		exportSector(planner, config, chosenX, chosenZ, "smoke-pipes-expected.nbt", false, false, true);
	}
	private static void exportAssemblySmoke() throws Exception {
		var config = BiomeChecks.config(); var planner = new NetherMegaPlanner(1, config);
		int best = Integer.MIN_VALUE, chosenX = 0, chosenZ = 0;
		for (int z = -16; z <= 16; z++) for (int x = -16; x <= 16; x++) {
			int rooms = 0, ruined = 0;
			for (int dz = 0; dz < 3; dz++) for (int dx = 0; dx < 3; dx++) {
				var a = planner.architecture(x * 3 + dx, z * 3 + dz); if (a == null) continue;
				rooms += Integer.bitCount(NetherMegaRooms.select(a, config.rooms())); if (a.ruined()) ruined++;
			}
			if (rooms < 2 || ruined == 0) continue;
			int score = rooms * 100 + ruined * 10 - Math.abs(x) - Math.abs(z);
			if (score > best) { best = score; chosenX = x; chosenZ = z; }
		}
		expect(best > 0, "no room/ruin smoke sample");
		exportSector(planner, config, chosenX, chosenZ, "smoke-rooms-expected.nbt", false, false, false);
	}
	private static void exportArchitectureSmoke(String variant) throws Exception {
		var config = BiomeChecks.config(); var planner = new NetherMegaPlanner(1, config);
		for (int radius = 0; radius <= 16; radius++) for (int sz = -radius; sz <= radius; sz++) for (int sx = -radius; sx <= radius; sx++) {
			if (Math.max(Math.abs(sx), Math.abs(sz)) != radius) continue;
			for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				var t = planner.tile(sx * 3 + x, sz * 3 + z); if (t == null || t.narrow()) continue;
				var spec = planner.architecture(sx * 3 + x, sz * 3 + z);
				if (spec != null && spec.module().equals("bridge_small") && spec.variant().equals(variant)) {
					exportSector(planner, config, sx, sz, "smoke-" + variant + "-expected.nbt", false, false, false); return;
				}
			}
		}
		throw new AssertionError("No architecture smoke sample " + variant);
	}
	private static void exportThickLootSmoke() throws Exception {
		var config = BiomeChecks.config(); var planner = new NetherMegaPlanner(1,config);
		for (int sz = -12; sz <= 12; sz++) for (int sx = -12; sx <= 12; sx++) {
			if (!planner.biome(sx,sz).equals("old_city")) continue;
			for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				int tx = sx*3+x, tz = sz*3+z; var tile = planner.tile(tx,tz); if (tile == null) continue;
				var decorations = NetherMegaDecor.placements(1,planner,tx,tz,tile,null,config.decor());
				var loot = NetherMegaLoot.plan(1,tx,tz,tile,config.loot(),null,decorations,AssemblyChecks::template);
				if (!loot.chests().isEmpty()) {
					exportSector(planner,config,sx,sz,"smoke-thick-loot-expected.nbt",false,false,false); return;
				}
			}
		}
		throw new AssertionError("No thick-columns loot smoke sector");
	}
	private static void exportLootSmoke() throws Exception {
		var config = BiomeChecks.config(); var planner = NetherMegaPlanner.get(1, config);
		for (int sz = -24; sz <= 24; sz++) for (int sx = -24; sx <= 24; sx++) {
			boolean loot = false, remnant = false, narrow = false;
			for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
				int tx = sx * 3 + x, tz = sz * 3 + z; var tile = planner.tile(tx,tz);
				loot |= NetherMegaLoot.count(1,tx,tz,tile,config.loot()) > 0;
				remnant |= NetherMegaRemnants.plan(1,planner,config,tx,tz) != null;
				narrow |= tile != null && tile.narrow();
			}
			if (loot && remnant && !narrow) { exportSector(planner,config,sx,sz,"smoke-loot-remnants-expected.nbt",false,false,false); return; }
		}
		throw new AssertionError("No mixed loot/remnant smoke sector");
	}
	private static void exportSector(NetherMegaPlanner planner, NetherMegaConfig config, int chosenX, int chosenZ,
		String file, boolean stairs, boolean solids, boolean narrow) throws Exception {
		CompoundTag data = new CompoundTag(); ListTag blocks = new ListTag(), architecture = new ListTag(), decorPieces = new ListTag(), assemblies = new ListTag(), foundationAssemblies = new ListTag(); int count = 0;
		ListTag lootPieces = new ListTag(), remnants = new ListTag();
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
			int tx = chosenX * 3 + x, tz = chosenZ * 3 + z, cx = tx * 48, cz = tz * 48;
			var t = planner.tile(tx, tz); if (t == null) {
				var remnant = NetherMegaRemnants.plan(1,planner,config,tx,tz);
				if (remnant != null) {
					remnants.add(remnant.save());
					for (var b : NetherMegaSupports.solidBlocks(NetherMegaRemnants.template(load(remnant.template()),remnant))) exportBlock(b.pos().offset(cx,0,cz),b.state(),true,blocks,config);
				}
				continue;
			}
			StructureTemplate module = load(t.template());
			var f = planner.foundation(tx, tz);
			var assignment = planner.architecture(tx, tz);
			if (f == null && assignment != null && NetherMegaRooms.select(assignment, config.rooms()) != 0) f = planner.roomFoundation(tx, tz);
			if (assignment != null) assignment = assignment.withFoundation(f == null ? null : f.template());
			var decorations = NetherMegaDecor.placements(1, planner, tx, tz, t, assignment, config.decor());
			var assembly = assignment == null ? null : NetherMegaAssembly.spec(assignment, config.rooms(), decorations,t.floorY());
			if (f != null) {
				count++;
				var spec = t.narrow() ? NetherMegaSupports.Spec.narrow(t.mask(), t.floorY()) : new NetherMegaSupports.Spec(t.mask(), t.low(), t.floorY(), t.platform(), f.solidMask(), false,
					planner.profile(t).foundations(config).densePillars7() && f.template().equals(NetherMegaPlanner.base("pillars_7/pillars_7")),
					planner.profile(t).foundations(config).densePillars3() && f.template().equals(NetherMegaPlanner.base("pillars_3/pillars_3"))).withPattern(planner.solidPattern(tx,tz));
				StructureTemplate foundationSource = load(f.template());
				if (f.template().equals(NetherMegaSolids.FULL) && f.solidMask() > 0)
					foundationSource = NetherMegaSolids.template(foundationSource, load(NetherMegaSolids.pattern(spec.solidPattern())), f.solidMask());
				var foundation = NetherMegaSupports.buildTemplate(module, foundationSource, spec);
				if (assembly != null) { foundation = NetherMegaFoundationGeometry.template(foundation, load(f.template()), assembly, t.floorY(),load(NetherMegaFoundationGeometry.SMALL)); foundationAssemblies.add(assembly.save()); }
				int shift = foundation.getSize().getX()>48 ? -(foundation.getSize().getX()-48)/2 : 0;
				for (var b : NetherMegaSupports.solidBlocks(foundation)) exportBlock(b.pos().offset(cx + shift, 0, cz + shift), b.state(), true, blocks, config);
			}
			if (assignment != null) {
				CompoundTag formal = assignment.save(); formal.putBoolean("Layer", false); architecture.add(formal);
				assemblies.add(assembly.save());
				for (var b : NetherMegaSupports.blocks(NetherMegaAssembly.template(AssemblyChecks::template, assembly), true))
					exportBlock(b.pos().offset(cx, t.floorY(), cz), b.state(), false, blocks, config);
			} else {
				if (t.narrow()) module = NetherMegaNarrowLayouts.template(module, t.mask());
				Rotation rotation = t.platform() || t.narrow() ? Rotation.NONE : NetherMegaStructure.rotationForMask(t.mask(), t.low());
				BlockPos origin = t.narrow() ? new BlockPos(cx, t.floorY(), cz) : NetherMegaStructure.placementFor(t.template(), rotation, cx, cz, t.floorY());
				placed(module, origin, new StructurePlaceSettings().setRotation(rotation)).forEach((p, state) -> exportBlock(p, state, false, blocks, config));
			}
			for (var decor : decorations) {
				if (assignment != null && NetherMegaDecor.erodes(decor.template())) continue;
				StructureTemplate details = NetherMegaDecorGeometry.template(load(decor.template()), decor.variant()); BlockPos local = decor.localOrigin();
				BlockPos decorOrigin = new BlockPos(cx + local.getX(), t.floorY() + 1 + local.getY(), cz + local.getZ());
				var placeSettings = new StructurePlaceSettings().setRotation(decor.rotation());
				Set<net.minecraft.world.level.block.Block> types = new HashSet<>();
				for (var b : NetherMegaSupports.blocks(details, true)) if (!b.state().is(Blocks.STRUCTURE_VOID)) types.add(b.state().getBlock());
				for (var type : types) for (var b : details.filterBlocks(decorOrigin, placeSettings, type))
					exportBlock(b.pos(), b.state(), false, blocks, config);
				decorPieces.add(StringTag.valueOf(decor.template().toString()));
			}
			var loot = NetherMegaLoot.plan(1,tx,tz,t,config.loot(),assembly,decorations,AssemblyChecks::template);
			if (!loot.chests().isEmpty()) {
				var entry = new CompoundTag(); entry.put("Spec",loot.save()); entry.putInt("X",cx); entry.putInt("Y",t.floorY()); entry.putInt("Z",cz); lootPieces.add(entry);
				for (var b : NetherMegaSupports.solidBlocks(NetherMegaLoot.template(loot))) exportBlock(b.pos().offset(cx,t.floorY(),cz),b.state(),false,blocks,config);
			}
		}
		// Architecture can intentionally replace the upper floor (alley's inlaid wood).
		Map<BlockPos, CompoundTag> finalBlocks = new LinkedHashMap<>();
		for (int i = 0; i < blocks.size(); i++) {
			CompoundTag b = blocks.getCompound(i); finalBlocks.put(new BlockPos(b.getInt("x"), b.getInt("y"), b.getInt("z")), b);
		}
		ListTag finalBlockTags = new ListTag(); finalBlockTags.addAll(finalBlocks.values());
		data.put("blocks", finalBlockTags); data.putInt("SupportPieces", count); data.putInt("SupportVersion", narrow ? 4 : 5);
		data.put("Architecture", architecture); data.putBoolean("DensePillars3", config.foundations().densePillars3());
		data.put("Assemblies", assemblies);
		data.put("FoundationAssemblies", foundationAssemblies);
		data.put("Loot",lootPieces); data.put("Remnants",remnants);
		if (file.contains("loot-remnants")) expect(!lootPieces.isEmpty() && !remnants.isEmpty(), "smoke sample must contain both loot and remnants");
		data.putBoolean("RequireRooms", file.contains("rooms"));
		data.put("Decor", decorPieces); data.putBoolean("RequireOldCity", file.contains("old-city"));
		data.putBoolean("RequirePathways", narrow && !file.contains("pipes"));
		data.putBoolean("RequirePipes", file.contains("pipes"));
		data.putBoolean("RequireCracks", true);
		data.put("CrackSettings", NetherMegaCracks.get(1, config.cracks()).save());
		data.putBoolean("RequireStairs", stairs);
		data.putBoolean("RequireSolids", solids);
		data.putInt("ChunkX", chosenX * 9); data.putInt("ChunkZ", chosenZ * 9);
		NbtIo.writeCompressed(data, Path.of(file));
		System.out.println(file + ": seed=1 sector=" + chosenX + "," + chosenZ + " chunks=" + (chosenX * 9) + "," + (chosenZ * 9) + " (9x9); " + blocks.size() + " blocks");
	}
	private static void exportBlock(BlockPos p, BlockState state, boolean support, ListTag output, NetherMegaConfig config) {
		state = NetherMegaCracks.get(1, config.cracks()).apply(p, state);
		CompoundTag tag = new CompoundTag();
		tag.putInt("x", p.getX()); tag.putInt("y", p.getY()); tag.putInt("z", p.getZ());
		tag.putString("Name", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
		tag.putBoolean("Support", support); output.add(tag);
	}

	private static void renderAtlas() throws Exception {
		BufferedImage image = new BufferedImage(1200, ((PICTURES.size() + 4) / 5) * 320, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics(); g.setColor(new Color(24, 28, 36)); g.fillRect(0, 0, image.getWidth(), image.getHeight());
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		for (int i = 0; i < PICTURES.size(); i++) {
			Picture v = PICTURES.get(i); int ox = i % 5 * 240 + 20, oz = i / 5 * 320 + 28;
			g.setColor(Color.WHITE); g.drawString(v.label.replace("null", "-"), ox, oz - 10);
			g.setColor(new Color(53, 59, 72)); g.fillRect(ox, oz, 192, 192);
			for (var p : v.floor.keySet()) { g.setColor(new Color(150 + (p.getY() - 46) * 5, 75, 75)); g.fillRect(ox + p.getX() * 4, oz + p.getZ() * 4, 4, 4); }
			g.setColor(new Color(237, 169, 65));
			for (var p : v.base.keySet()) { g.fillRect(ox + p.getX() * 4, oz + p.getZ() * 4, 4, 4); g.fillRect(ox + p.getZ() * 4, oz + 295 - p.getY() * 2, 4, 2); }
			g.setColor(new Color(160, 176, 190));
			for (var p : v.floor.keySet()) g.fillRect(ox + p.getZ() * 4, oz + 295 - p.getY() * 2, 4, 2);
			g.setColor(new Color(72, 84, 100));
			for (int p = 0; p <= 192; p += 64) { g.drawLine(ox + p, oz, ox + p, oz + 192); g.drawLine(ox, oz + p, ox + 192, oz + p); }
		}
		g.dispose(); ImageIO.write(image, "png", Path.of("module-foundation-atlas.png").toFile());
	}

	private static void checkBedrockProtection() {
		for (var existing : List.of(Blocks.BEDROCK, Blocks.NETHERRACK, Blocks.AIR, Blocks.LAVA)) {
			LevelReader level = (LevelReader) Proxy.newProxyInstance(LevelReader.class.getClassLoader(), new Class<?>[]{LevelReader.class},
				(proxy, method, args) -> { if (method.getName().equals("getBlockState")) return existing.defaultBlockState(); throw new UnsupportedOperationException(method.getName()); });
			var original = new StructureTemplate.StructureBlockInfo(BlockPos.ZERO, Blocks.NETHER_BRICKS.defaultBlockState(), null);
			var processed = original; var settings = NetherMegaPiece.supportSettings();
			for (var processor : settings.getProcessors()) { processed = processor.processBlock(level, BlockPos.ZERO, BlockPos.ZERO, original, processed, settings); if (processed == null) break; }
			expect(existing == Blocks.BEDROCK ? processed == null : processed != null && processed.state().is(Blocks.NETHER_BRICKS), "bedrock protection " + existing);
		}
	}
	private static void checkCreativeDefaults() {
		for (GameType mode : GameType.values()) for (boolean initialized : new boolean[]{false, true}) {
			LevelSettings settings = new LevelSettings("test", mode, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
			PrimaryLevelData data = new PrimaryLevelData(settings, new WorldOptions(1, true, false), PrimaryLevelData.SpecialWorldProperty.NONE, Lifecycle.stable());
			data.setDayTime(18000L); data.setRaining(true); data.setThundering(true); data.setRainTime(100); data.setThunderTime(200); data.setClearWeatherTime(300); data.setInitialized(initialized);
			CreativeWorldDefaults.apply(data, null); boolean creative = mode == GameType.CREATIVE && !initialized;
			expect(data.getDayTime() == (creative ? 6000L : 18000L), "initial day " + mode);
			expect(data.isRaining() == !creative && data.isThundering() == !creative, "initial weather " + mode);
			expect(data.getRainTime() == (creative ? 0 : 100) && data.getThunderTime() == (creative ? 0 : 200) && data.getClearWeatherTime() == (creative ? 0 : 300), "weather timers");
			GameRules restored = new GameRules(new Dynamic<>(NbtOps.INSTANCE, data.getGameRules().createTag()));
			expect(restored.getBoolean(GameRules.RULE_DAYLIGHT) == !creative && restored.getBoolean(GameRules.RULE_WEATHER_CYCLE) == !creative, "saved creative gamerules");
		}
	}
	static boolean onFace(Direction side, int x, int z) { return switch (side) { case NORTH -> z == 0; case EAST -> x == 47; case SOUTH -> z == 47; case WEST -> x == 0; default -> false; }; }
	static int bit(Direction d) { return switch (d) { case NORTH -> 1; case EAST -> 2; case SOUTH -> 4; case WEST -> 8; default -> throw new IllegalArgumentException(); }; }
	static void expect(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
	private record FaceBlock(int lane, int y) {}
	private record Picture(String label, Map<BlockPos, BlockState> floor, Map<BlockPos, BlockState> base) {}
	private record Variant(String label, int mask, Direction low, int floor, Map<Direction, Set<FaceBlock>> edges) {
		int height(Direction side) { return floor + (low != null && side != low ? 12 : 0); }
	}
}
