package name.modid;

import com.mojang.serialization.Dynamic;
import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Standalone regression checks using the same templates and placement code as worldgen. */
public final class WorldGenerationChecks {
	private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
	private static final List<String> FAILURES = new ArrayList<>();
	private static final Map<ResourceLocation, StructureTemplate> TEMPLATES = new HashMap<>();
	private static int variants;
	private static int pairedSeams;
	private static int layoutSeams;
	private static int supportVariants;
	private static int oldStairs, newStairs, sectors, edgeSupports, interiorSupports, interiorEmpty;
	private static Sector smokeSector;

	public static void main(String[] args) throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		checkCreativeDefaults();
		checkBedrockProtection();
		List<Variant> canonical = new ArrayList<>();
		// Origins include negative coordinates and the last cell in a sector. All
		// placed blocks must remain inside the sector's vanilla reference radius.
		for (BlockPos origin : List.of(new BlockPos(0, 0, 0), new BlockPos(-144, 0, -144), new BlockPos(96, 0, 96))) {
			for (int floor : new int[]{46, 58}) {
				for (int mask = 1; mask < 16; mask++) {
					Variant variant = checkVariant(mask, null, origin.offset(0, floor, 0));
					if (origin.equals(BlockPos.ZERO)) canonical.add(variant);
				}
				for (Direction low : SIDES) {
					int mask = bit(low) | bit(low.getOpposite());
					Variant variant = checkVariant(mask, low, origin.offset(0, floor, 0));
					if (origin.equals(BlockPos.ZERO)) canonical.add(variant);
				}
			}
		}
		for (Variant a : canonical) for (Variant b : canonical) for (Direction side : SIDES) {
			if ((a.mask & bit(side)) == 0 || (b.mask & bit(side.getOpposite())) == 0) continue;
			if (a.height(side) != b.height(side.getOpposite())) continue;
			expect(a.edges.get(side).equals(b.edges.get(side.getOpposite())), "pair " + a.label + " -> " + side + " -> " + b.label);
			pairedSeams++;
		}
		checkLayouts();
		renderAtlas(canonical);
		renderSupportAtlas(canonical, NetherMegaSupports.EDGE);
		renderSupportAtlas(canonical, NetherMegaSupports.INTERIOR);
		exportSmokeExpectations();
		if (!FAILURES.isEmpty()) {
			FAILURES.stream().limit(35).forEach(System.err::println);
			throw new AssertionError(FAILURES.size() + " world-generation checks failed");
		}
		System.out.println("PASS: creative defaults and saved gamerules; " + variants + " NBT placements; "
			+ pairedSeams + " adjacent module pairs; " + layoutSeams + " seeded layout seams (including sector borders and stairs).");
		System.out.println("PASS: " + supportVariants + " support assemblies, bedrock protection and support save/load; "
			+ edgeSupports + " edge supports; interior 50/50 = " + interiorSupports + "/" + interiorEmpty + ".");
		System.out.println("Stair sectors on identical seeds: " + oldStairs + " -> " + newStairs + " / " + sectors
			+ " nonempty sectors (" + String.format(java.util.Locale.ROOT, "%.2fx", (double) newStairs / oldStairs) + ").");
		System.out.println("Stair/support smoke sample: seed=1 sector=" + smokeSector);
	}

	private static StructureTemplate loadTemplate(ResourceLocation id) throws Exception {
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
		StructureTemplate template = loadTemplate(id);
		Rotation rotation = NetherMegaStructure.rotationForMask(mask, low);
		BlockPos placement = NetherMegaStructure.placementFor(id, rotation, cell.getX(), cell.getZ(), cell.getY());
		String label = id.getPath().substring(id.getPath().lastIndexOf('/') + 1) + " mask=" + mask + " " + rotation + " low=" + low + " at=" + cell;
		StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation);
		Set<BlockPos> blocks = new HashSet<>();
		for (var info : template.filterBlocks(placement, settings, Blocks.NETHER_BRICKS)) blocks.add(info.pos());
		expect(!blocks.isEmpty(), "empty " + label);
		expect(blocks.stream().allMatch(p -> p.getX() >= cell.getX() && p.getX() < cell.getX() + 48
			&& p.getZ() >= cell.getZ() && p.getZ() < cell.getZ() + 48), "outside cell " + label);

		Map<Direction, Set<FaceBlock>> edges = new HashMap<>();
		Variant variant = new Variant(label, mask, low, cell.getY(), edges, blocks);
		for (Direction side : SIDES) {
			Set<FaceBlock> actual = new HashSet<>();
			for (BlockPos p : blocks) {
				int x = p.getX() - cell.getX(), z = p.getZ() - cell.getZ();
				boolean onFace = switch (side) {
					case NORTH -> z == 0;
					case EAST -> x == 47;
					case SOUTH -> z == 47;
					case WEST -> x == 0;
					default -> false;
				};
				if (onFace) actual.add(new FaceBlock(side.getAxis() == Direction.Axis.X ? z : x, p.getY()));
			}
			Set<FaceBlock> expected = new HashSet<>();
			if ((mask & bit(side)) != 0) {
				for (int lane = 12; lane <= 35; lane++) for (int y = 0; y < 2; y++) expected.add(new FaceBlock(lane, variant.height(side) + y));
			}
			edges.put(side, actual);
			expect(actual.equals(expected), "port " + side + " " + label + " expected=" + expected.size() + " actual=" + actual.size());
		}

		// Exercise Minecraft's actual bounding-box clipping, not just a second
		// implementation of the rotation formulas. No block may disappear at a chunk seam.
		Set<BlockPos> clipped = new HashSet<>();
		for (int x = 0; x < 48; x += 16) for (int z = 0; z < 48; z += 16) {
			settings.setBoundingBox(new BoundingBox(cell.getX() + x, 0, cell.getZ() + z, cell.getX() + x + 15, 255, cell.getZ() + z + 15));
			for (var info : template.filterBlocks(placement, settings, Blocks.NETHER_BRICKS)) clipped.add(info.pos());
		}
		expect(clipped.equals(blocks), "chunk clipping " + label);
		checkSupports(variant, cell, template);
		variants++;
		return variant;
	}

	private static void checkLayouts() {
		for (long seed : new long[]{0, 1, -1, 42, 123456789, Long.MIN_VALUE, Long.MAX_VALUE}) {
			Map<Sector, NetherMegaStructure.Layout> layouts = new HashMap<>();
			for (int sx = -8; sx <= 8; sx++) for (int sz = -8; sz <= 8; sz++) {
				if (NetherMegaStructure.isEmptySector(seed, sx, sz)) continue;
				var layout = layouts.computeIfAbsent(new Sector(sx, sz), p -> NetherMegaStructure.createLayout(seed, p.x, p.z));
				var old = NetherMegaStructure.createLayout(seed, sx, sz, 15);
				sectors++;
				if (old.stairX() >= 0) oldStairs++;
				if (layout.stairX() >= 0) newStairs++;
				if (seed == 1 && layout.stairX() >= 0 && (smokeSector == null || Math.abs(sx) + Math.abs(sz) < Math.abs(smokeSector.x) + Math.abs(smokeSector.z)))
					smokeSector = new Sector(sx, sz);
				expect(old.stairX() < 0 || layout.stairX() == old.stairX() && layout.stairZ() == old.stairZ()
					&& layout.stairLowDirection() == old.stairLowDirection(), "existing stair changed");
				for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) {
					expect(old.mask()[z][x] == layout.mask()[z][x] && old.active()[z][x] == layout.active()[z][x], "horizontal layout changed");
					ResourceLocation selected = NetherMegaSupports.selectTemplate(seed, sx, sz, layout, x, z);
					if (!layout.active()[z][x] || layout.mask()[z][x] == 0) {
						expect(selected == null, "support in empty cell");
						continue;
					}
					boolean emptyNeighbour = false;
					for (Direction side : SIDES) {
						int tx = sx * 3 + x + side.getStepX(), tz = sz * 3 + z + side.getStepZ();
						Sector n = new Sector(Math.floorDiv(tx, 3), Math.floorDiv(tz, 3));
						if (NetherMegaStructure.isEmptySector(seed, n.x, n.z)) { emptyNeighbour = true; continue; }
						var neighbour = layouts.computeIfAbsent(n, p -> NetherMegaStructure.createLayout(seed, p.x, p.z));
						int nx = Math.floorMod(tx, 3), nz = Math.floorMod(tz, 3);
						if (!neighbour.active()[nz][nx] || neighbour.mask()[nz][nx] == 0) emptyNeighbour = true;
					}
					if (emptyNeighbour) {
						expect(NetherMegaSupports.EDGE.equals(selected), "missing edge pillars");
						edgeSupports++;
					} else {
						expect(selected == null || NetherMegaSupports.INTERIOR.equals(selected), "wrong interior pillars");
						if (selected == null) interiorEmpty++; else interiorSupports++;
					}
					expect(java.util.Objects.equals(selected, NetherMegaSupports.selectTemplate(seed, sx, sz, layout, x, z)), "nondeterministic pillars");
				}
				for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) for (Direction side : SIDES) {
					if ((layout.mask()[z][x] & bit(side)) == 0) continue;
					int tx = sx * 3 + x + side.getStepX(), tz = sz * 3 + z + side.getStepZ();
					Sector neighbour = new Sector(Math.floorDiv(tx, 3), Math.floorDiv(tz, 3));
					int nx = Math.floorMod(tx, 3), nz = Math.floorMod(tz, 3);
					expect(!NetherMegaStructure.isEmptySector(seed, neighbour.x, neighbour.z), "exit into empty sector");
					var other = layouts.computeIfAbsent(neighbour, p -> NetherMegaStructure.createLayout(seed, p.x, p.z));
					expect((other.mask()[nz][nx] & bit(side.getOpposite())) != 0, "non-reciprocal sector/tile exit");
					expect(height(layout, x, z, side) == height(other, nx, nz, side.getOpposite()), "different floors across a seam");
					layoutSeams++;
				}
			}
		}
		expect(oldStairs > 0 && newStairs >= oldStairs * 4, "stairs not substantially more common");
		double ratio = (double) interiorSupports / (interiorSupports + interiorEmpty);
		expect(ratio > 0.45 && ratio < 0.55 && edgeSupports > 0, "support distribution " + ratio);
	}

	private static void checkSupports(Variant parent, BlockPos cell, StructureTemplate module) throws Exception {
		Map<BlockPos, Integer> underside = new HashMap<>();
		for (BlockPos p : parent.blocks) underside.merge(p.atY(0), p.getY(), Math::min);
		for (ResourceLocation id : List.of(NetherMegaSupports.EDGE, NetherMegaSupports.INTERIOR)) {
			StructureTemplate original = loadTemplate(id);
			var spec = new NetherMegaSupports.Spec(parent.mask, parent.low, cell.getY());
			expect(spec.equals(NetherMegaSupports.Spec.load(spec.save())), "support save/load " + spec);
			StructureTemplate assembled = NetherMegaSupports.buildTemplate(module, original, spec);
			BlockPos origin = cell.atY(0);
			Set<BlockPos> placed = new HashSet<>();
			for (var block : NetherMegaSupports.solidBlocks(assembled)) {
				BlockPos p = block.pos().offset(origin);
				placed.add(p);
				Integer floor = underside.get(p.atY(0));
				expect(floor != null && p.getY() <= floor && p.getY() >= 0, "support outside/beyond floor " + parent.label + " " + p);
				expect(p.getX() >= cell.getX() && p.getX() < cell.getX() + 48 && p.getZ() >= cell.getZ() && p.getZ() < cell.getZ() + 48,
					"support outside cell " + parent.label);
			}
			var stations = NetherMegaSupports.stations(parent.mask, original.getSize().getX(), original.getSize().getZ());
			expect(stations.size() == Integer.bitCount(parent.mask), "support count " + parent.label);
			Set<BlockPos> stationFootprints = new HashSet<>();
			for (var station : stations) {
				// Use the game's rotation and block-state transformations as the oracle.
				StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(station.rotation());
				for (var blockType : List.of(Blocks.NETHER_BRICKS, Blocks.NETHER_BRICK_WALL)) {
					for (var block : original.filterBlocks(station.origin().offset(origin), settings, blockType)) {
						BlockPos column = block.pos().atY(0);
						if (block.pos().getY() == 46) {
							expect(stationFootprints.add(column), "overlapping support caps " + parent.label);
							Integer floor = underside.get(column);
							expect(floor != null && placed.contains(column.atY(floor)), "floating cap " + parent.label);
						}
						if (block.pos().getY() == 0) {
							Integer floor = underside.get(column);
							if (floor != null) for (int y = 0; y <= floor; y++) expect(placed.contains(column.atY(y)), "broken shaft " + parent.label);
						}
					}
				}
			}
			Set<BlockPos> clipped = new HashSet<>();
			for (int x = 0; x < 48; x += 16) for (int z = 0; z < 48; z += 16) {
				StructurePlaceSettings settings = new StructurePlaceSettings().setBoundingBox(new BoundingBox(
					cell.getX() + x, 0, cell.getZ() + z, cell.getX() + x + 15, 191, cell.getZ() + z + 15));
				for (var blockType : List.of(Blocks.NETHER_BRICKS, Blocks.NETHER_BRICK_WALL))
					for (var block : assembled.filterBlocks(origin, settings, blockType)) clipped.add(block.pos());
			}
			expect(clipped.equals(placed), "support chunk clipping " + parent.label);
			supportVariants++;
		}
	}

	private static void checkBedrockProtection() {
		for (var existing : List.of(Blocks.BEDROCK, Blocks.NETHERRACK, Blocks.AIR, Blocks.LAVA)) {
			LevelReader level = (LevelReader) Proxy.newProxyInstance(LevelReader.class.getClassLoader(), new Class<?>[]{LevelReader.class},
				(proxy, method, args) -> { if (method.getName().equals("getBlockState")) return existing.defaultBlockState();
					throw new UnsupportedOperationException(method.getName()); });
			var original = new StructureTemplate.StructureBlockInfo(BlockPos.ZERO, Blocks.NETHER_BRICKS.defaultBlockState(), null);
			var processed = original;
			var settings = NetherMegaPiece.supportSettings();
			for (var processor : settings.getProcessors()) {
				processed = processor.processBlock(level, BlockPos.ZERO, BlockPos.ZERO, original, processed, settings);
				if (processed == null) break;
			}
			expect(existing == Blocks.BEDROCK ? processed == null : processed != null && processed.state().is(Blocks.NETHER_BRICKS),
				"bedrock preservation / terrain embedding " + existing);
		}
	}

	private static int height(NetherMegaStructure.Layout layout, int x, int z, Direction side) {
		if (x == layout.stairX() && z == layout.stairZ()) return side == layout.stairLowDirection() ? 46 : 58;
		return layout.floorTwo()[z][x] ? 58 : 46;
	}

	private static void checkCreativeDefaults() {
		for (GameType mode : GameType.values()) for (boolean initialized : new boolean[]{false, true}) {
			LevelSettings settings = new LevelSettings("test", mode, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
			PrimaryLevelData data = new PrimaryLevelData(settings, new WorldOptions(1, true, false), PrimaryLevelData.SpecialWorldProperty.NONE, Lifecycle.stable());
			data.setDayTime(18000L);
			data.setRaining(true);
			data.setThundering(true);
			data.setRainTime(100);
			data.setThunderTime(200);
			data.setClearWeatherTime(300);
			data.setInitialized(initialized);
			CreativeWorldDefaults.apply(data, null);
			boolean creative = mode == GameType.CREATIVE && !initialized;
			expect(data.getDayTime() == (creative ? 6000L : 18000L), "initial day " + mode);
			expect(data.isRaining() == !creative && data.isThundering() == !creative, "initial weather " + mode);
			expect(data.getRainTime() == (creative ? 0 : 100) && data.getThunderTime() == (creative ? 0 : 200)
				&& data.getClearWeatherTime() == (creative ? 0 : 300), "weather timers " + mode);
			GameRules restored = new GameRules(new Dynamic<>(NbtOps.INSTANCE, data.getGameRules().createTag()));
			expect(restored.getBoolean(GameRules.RULE_DAYLIGHT) == !creative && restored.getBoolean(GameRules.RULE_WEATHER_CYCLE) == !creative, "saved cycles " + mode);
		}
	}

	private static void renderAtlas(List<Variant> variants) throws Exception {
		BufferedImage image = new BufferedImage(1100, 1000, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(new Color(24, 28, 36));
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		int index = 0;
		for (Variant variant : variants) {
			if (variant.baseY != 46) continue;
			int ox = (index % 5) * 220 + 14, oz = (index / 5) * 250 + 48;
			g.setColor(Color.WHITE);
			g.setFont(new Font("SansSerif", Font.PLAIN, 12));
			String name = variant.label.split(" ")[0];
			g.drawString(name + " / mask " + variant.mask, ox, oz - 27);
			String directions = "";
			for (Direction side : SIDES) if ((variant.mask & bit(side)) != 0) directions += side.getName().substring(0, 1).toUpperCase() + " ";
			g.drawString("Exits: " + directions + (variant.low == null ? "" : "/ low: " + variant.low.getName()), ox, oz - 10);
			g.setColor(new Color(53, 59, 72));
			g.fillRect(ox, oz, 192, 192);
			Map<BlockPos, Integer> heights = new HashMap<>();
			for (BlockPos p : variant.blocks) heights.merge(new BlockPos(p.getX(), 0, p.getZ()), p.getY(), Math::max);
			for (var entry : heights.entrySet()) {
				int rise = entry.getValue() - variant.baseY;
				g.setColor(new Color(148 + rise * 6, 69 + rise * 6, 68));
				g.fillRect(ox + entry.getKey().getX() * 4, oz + entry.getKey().getZ() * 4, 4, 4);
			}
			g.setColor(new Color(72, 84, 100));
			for (int p = 0; p <= 192; p += 64) {
				g.drawLine(ox + p, oz, ox + p, oz + 192);
				g.drawLine(ox, oz + p, ox + 192, oz + p);
			}
			g.setColor(new Color(85, 218, 158));
			if ((variant.mask & 1) != 0) g.fillRect(ox + 48, oz, 96, 2);
			if ((variant.mask & 2) != 0) g.fillRect(ox + 190, oz + 48, 2, 96);
			if ((variant.mask & 4) != 0) g.fillRect(ox + 48, oz + 190, 96, 2);
			if ((variant.mask & 8) != 0) g.fillRect(ox, oz + 48, 2, 96);
			index++;
		}
		g.dispose();
		ImageIO.write(image, "png", Path.of("module-atlas.png").toFile());
	}

	private static void renderSupportAtlas(List<Variant> variants, ResourceLocation supportId) throws Exception {
		BufferedImage image = new BufferedImage(1200, 1520, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(new Color(24, 28, 36));
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		int index = 0;
		for (Variant variant : variants) {
			if (variant.baseY != 46) continue;
			int ox = (index % 5) * 240 + 20, oz = (index / 5) * 380 + 35;
			g.setColor(Color.WHITE);
			g.setFont(new Font("SansSerif", Font.PLAIN, 12));
			g.drawString(variant.label.split(" ")[0] + " / mask " + variant.mask, ox, oz - 17);
			g.setColor(new Color(53, 59, 72));
			g.fillRect(ox, oz, 192, 192);
			g.setColor(new Color(106, 112, 124));
			for (BlockPos p : variant.blocks) g.fillRect(ox + p.getX() * 4, oz + p.getZ() * 4, 4, 4);
			StructureTemplate module = loadTemplate(NetherMegaStructure.templateForMask(variant.mask, variant.low != null));
			StructureTemplate assembled = NetherMegaSupports.buildTemplate(module, loadTemplate(supportId),
				new NetherMegaSupports.Spec(variant.mask, variant.low, variant.baseY));
			var supportBlocks = NetherMegaSupports.solidBlocks(assembled);
			g.setColor(new Color(237, 169, 65));
			for (var block : supportBlocks) {
				BlockPos p = block.pos();
				g.fillRect(ox + p.getX() * 4, oz + p.getZ() * 4, 4, 4);
			}
			int sideY = oz + 330;
			// View along the straight module's long axis; other shapes along Z.
			boolean alongX = variant.mask == 10;
			g.setColor(new Color(237, 169, 65));
			for (var block : supportBlocks) {
				BlockPos p = block.pos();
				g.fillRect(ox + (alongX ? p.getX() : p.getZ()) * 4, sideY - p.getY() * 2, 4, 2);
			}
			g.setColor(new Color(168, 176, 190));
			for (BlockPos p : variant.blocks) g.fillRect(ox + (alongX ? p.getX() : p.getZ()) * 4, sideY - p.getY() * 2, 4, 2);
			g.setColor(new Color(93, 198, 217));
			g.drawLine(ox, sideY + 2, ox + 192, sideY + 2);
			g.drawString("Bedrock / Y=0", ox, sideY + 16);
			index++;
		}
		g.dispose();
		String name = supportId.getPath().substring(supportId.getPath().lastIndexOf('/') + 1);
		ImageIO.write(image, "png", Path.of("support-atlas-" + name + ".png").toFile());
	}

	private static void exportSmokeExpectations() throws Exception {
		var layout = NetherMegaStructure.createLayout(1, smokeSector.x, smokeSector.z);
		CompoundTag data = new CompoundTag();
		ListTag blocks = new ListTag();
		int supports = 0;
		for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
			if (!layout.active()[z][x] || layout.mask()[z][x] == 0) continue;
			int cx = smokeSector.x * 144 + x * 48, cz = smokeSector.z * 144 + z * 48;
			boolean stairs = x == layout.stairX() && z == layout.stairZ();
			int y = layout.floorTwo()[z][x] ? 58 : 46;
			Direction low = stairs ? layout.stairLowDirection() : null;
			ResourceLocation moduleId = NetherMegaStructure.templateForMask(layout.mask()[z][x], stairs);
			StructureTemplate module = loadTemplate(moduleId);
			ResourceLocation supportId = NetherMegaSupports.selectTemplate(1, smokeSector.x, smokeSector.z, layout, x, z);
			if (supportId != null) {
				supports++;
				StructureTemplate foundation = NetherMegaSupports.buildTemplate(module, loadTemplate(supportId),
					new NetherMegaSupports.Spec(layout.mask()[z][x], low, y));
				for (var block : NetherMegaSupports.solidBlocks(foundation)) exportBlock(block.pos().offset(cx, 0, cz), block.state().getBlock(), true, blocks);
			}
			Rotation rotation = NetherMegaStructure.rotationForMask(layout.mask()[z][x], low);
			BlockPos origin = NetherMegaStructure.placementFor(moduleId, rotation, cx, cz, y);
			for (var block : module.filterBlocks(origin, new StructurePlaceSettings().setRotation(rotation), Blocks.NETHER_BRICKS))
				exportBlock(block.pos(), block.state().getBlock(), false, blocks);
		}
		data.put("blocks", blocks);
		data.putInt("SupportPieces", supports);
		data.putInt("ChunkX", smokeSector.x * 9);
		data.putInt("ChunkZ", smokeSector.z * 9);
		NbtIo.writeCompressed(data, Path.of("smoke-expected.nbt"));
	}

	private static void exportBlock(BlockPos p, net.minecraft.world.level.block.Block block, boolean support, ListTag output) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("x", p.getX()); tag.putInt("y", p.getY()); tag.putInt("z", p.getZ());
		tag.putString("Name", BuiltInRegistries.BLOCK.getKey(block).toString());
		tag.putBoolean("Support", support);
		output.add(tag);
	}

	private static int bit(Direction direction) {
		return switch (direction) {
			case NORTH -> 1;
			case EAST -> 2;
			case SOUTH -> 4;
			case WEST -> 8;
			default -> throw new IllegalArgumentException();
		};
	}

	private static void expect(boolean condition, String message) {
		if (!condition) FAILURES.add(message);
	}

	private record Sector(int x, int z) {}
	private record FaceBlock(int lane, int y) {}
	private record Variant(String label, int mask, Direction low, int baseY, Map<Direction, Set<FaceBlock>> edges, Set<BlockPos> blocks) {
		int height(Direction side) { return baseY + (low != null && side != low ? 12 : 0); }
	}
}
