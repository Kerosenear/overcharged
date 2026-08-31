package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.nbt.CompoundTag;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;
import static name.modid.WorldGenerationChecks.expect;

/** Shape/readback checks and a diagnostic preview of the actual fracture field. */
final class CrackChecks {
	static void run() throws Exception {
		var config = NetherMegaConfig.Cracks.DEFAULT;
		var field = NetherMegaCracks.get(1, config);
		var restored = NetherMegaCracks.load(field.save());
		expect(field.save().getCompound("settings").getAllKeys().size() == 7, "save must include default fracture/noise settings explicitly");
		expect(restored.save().equals(field.save()), "crack settings/seed save-load");
		var disabled = NetherMegaCracks.get(1, new NetherMegaConfig.Cracks(false, config.spacing(), config.density(), config.length(), config.width(), config.branchChance()));
		var otherSeed = NetherMegaCracks.get(2, config);
		List<BlockPos> samples = new ArrayList<>(); List<Boolean> before = new ArrayList<>();
		int cracked = 0, differentSeed = 0;
		for (int z = -64; z < 64; z++) for (int x = -64; x < 64; x++) {
			BlockPos p = new BlockPos(x, 47, z); boolean value = field.isCracked(x, 47, z);
			samples.add(p); before.add(value); if (value) cracked++;
			if (value != otherSeed.isCracked(x, 47, z)) differentSeed++;
			expect(!disabled.isCracked(x, 47, z), "disabled cracks");
		}
		expect(cracked > 200 && cracked < 2500, "unreasonable crack density " + cracked);
		expect(differentSeed > 200, "cracks ignore world seed");
		field.clearCache();
		for (int i = samples.size() - 1; i >= 0; i--) {
			var p = samples.get(i);
			expect(before.get(i) == restored.isCracked(p.getX(), p.getY(), p.getZ()), "crack load order/section seam/cache eviction");
		}
		BlockPos hit = samples.get(before.indexOf(true));
		for (var block : List.of(Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.NETHER_BRICK_STAIRS,
			Blocks.NETHER_BRICK_WALL, Blocks.BEDROCK, Blocks.AIR, Blocks.LAVA, Blocks.CHISELED_NETHER_BRICKS)) {
			var expected = block == Blocks.NETHER_BRICKS ? Blocks.CRACKED_NETHER_BRICKS.defaultBlockState() : block.defaultBlockState();
			expect(field.apply(hit, block.defaultBlockState()).equals(expected), "cracks alter unsupported block shape " + block);
		}
		CompoundTag marker = new CompoundTag(); marker.putString("retained", "yes");
		var original = new StructureBlockInfo(BlockPos.ZERO, Blocks.NETHER_BRICKS.defaultBlockState(), marker);
		var current = new StructureBlockInfo(hit, original.state(), marker);
		var transformed = field.processBlock(null, new BlockPos(777, 0, 777), BlockPos.ZERO, original, current, new StructurePlaceSettings());
		expect(transformed.pos().equals(hit) && transformed.nbt().equals(marker) && transformed.state().is(Blocks.CRACKED_NETHER_BRICKS),
			"processor must use final world position and retain block metadata");
		var lines = NetherMegaCracks.get(1, new NetherMegaConfig.Cracks(true, config.spacing(), config.density(), config.length(), config.width(), config.branchChance()));
		for (int plane = 0; plane < 3; plane++) checkLines(lines, plane);
		var oldTag = lines.save(); oldTag.getCompound("settings").remove("noise_chance");
		var old = NetherMegaCracks.load(oldTag);
		var noise = NetherMegaCracks.get(1, new NetherMegaConfig.Cracks(true, 32, 0, 28, 1.15, .65, .08));
		var all = NetherMegaCracks.get(1, new NetherMegaConfig.Cracks(true, 32, 0, 28, 1.15, .65, 1));
		int noiseCount = 0, added = 0;
		for (int y : new int[]{0, 23, 47}) for (int z = -64; z < 64; z++) for (int x = -64; x < 64; x++) {
			boolean a = lines.isCracked(x, y, z), b = noise.isCracked(x, y, z), c = field.isCracked(x, y, z);
			expect(c == (a || b), "combined noise erased a fracture or broke shared coordinates");
			expect(old.isCracked(x, y, z) == a, "old saved starts gained noise");
			expect(all.isCracked(x, y, z), "100% noise with zero fracture density");
			if (b) noiseCount++; if (c && !a) added++;
		}
		expect(Math.abs(noiseCount / 49152.0 - .08) < .005 && added > 3000, "8% noise distribution");
		System.out.println("PASS: additional noise=" + noiseCount + "/49152; newly cracked outside fractures=" + added + "; legacy starts unchanged.");
		render(field);
		System.out.println("PASS: crack field, saved settings/seed, world-space seams, block-shape preservation; " + cracked + "/16384 cracked floor blocks.");
	}

	private static boolean sample(NetherMegaCracks field, int plane, int a, int b) {
		return switch (plane) {
			case 0 -> field.isCracked(a, 47, b);
			case 1 -> field.isCracked(a, b, 17);
			default -> field.isCracked(17, b, a);
		};
	}
	private static void checkLines(NetherMegaCracks field, int plane) {
		Set<Point> points = new HashSet<>();
		for (int b = 0; b < 80; b++) for (int a = -128; a < 128; a++) if (sample(field, plane, a, b)) points.add(new Point(a, b));
		int isolated = 0, largest = 0, largeClusters = 0;
		for (var p : points) {
			boolean neighbour = false;
			for (int da = -1; da <= 1; da++) for (int db = -1; db <= 1; db++)
				if ((da != 0 || db != 0) && points.contains(new Point(p.a + da, p.b + db))) neighbour = true;
			if (!neighbour) isolated++;
		}
		Set<Point> unseen = new HashSet<>(points);
		while (!unseen.isEmpty()) {
			Point first = unseen.iterator().next(); unseen.remove(first);
			ArrayDeque<Point> queue = new ArrayDeque<>(); queue.add(first);
			int count = 0, minA = first.a, maxA = first.a, minB = first.b, maxB = first.b;
			while (!queue.isEmpty()) {
				var p = queue.removeFirst(); count++;
				minA = Math.min(minA, p.a); maxA = Math.max(maxA, p.a); minB = Math.min(minB, p.b); maxB = Math.max(maxB, p.b);
				for (int da = -1; da <= 1; da++) for (int db = -1; db <= 1; db++) {
					Point n = new Point(p.a + da, p.b + db); if (unseen.remove(n)) queue.add(n);
				}
			}
			largest = Math.max(largest, count);
			if (count >= 20) {
				largeClusters++;
				double fill = (double) count / ((maxA - minA + 1) * (maxB - minB + 1));
				expect(fill < .65, "crack forms a dense spot rather than a line, plane=" + plane + " fill=" + fill);
			}
		}
		expect(points.size() > 100 && isolated < points.size() * .06 && largest > 30 && largeClusters >= 3,
			"disconnected crack noise on plane " + plane + ": points=" + points.size() + " isolated=" + isolated + " largest=" + largest);
		System.out.println("Crack plane " + plane + ": " + points.size() + " blocks, " + isolated + " isolated, largest connected line=" + largest);
	}

	private static void render(NetherMegaCracks field) throws Exception {
		BufferedImage image = new BufferedImage(1560, 890, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics(); g.setColor(new Color(24, 28, 36)); g.fillRect(0, 0, 1560, 890);
		g.setFont(new Font("SansSerif", Font.PLAIN, 16));
		BufferedImage brick = ImageIO.read(Objects.requireNonNull(CrackChecks.class.getResourceAsStream("/assets/minecraft/textures/block/nether_bricks.png")));
		BufferedImage cracked = ImageIO.read(Objects.requireNonNull(CrackChecks.class.getResourceAsStream("/assets/minecraft/textures/block/cracked_nether_bricks.png")));
		for (int plane = 0; plane < 3; plane++) {
			int ox = plane == 0 ? 12 : 804, oy = plane == 2 ? 466 : 40;
			g.setColor(Color.WHITE); g.drawString(plane == 0 ? "Floor / XZ / Y=47" : plane == 1 ? "Foundation / XY / Z=17" : "Foundation / ZY / X=17", ox, oy - 12);
			int width = plane == 0 ? 128 : 120, height = plane == 0 ? 128 : 64;
			for (int b = 0; b < height; b++) for (int a = 0; a < width; a++) {
				boolean value = sample(field, plane, a - 64, plane == 0 ? b - 64 : height - b - 1);
				g.drawImage(value ? cracked : brick, ox + a * 6, oy + b * 6, 6, 6, null);
				// Subtle outline exposes macro line topology without disguising texture choice.
				if (value) { g.setColor(new Color(245, 175, 95, 70)); g.drawRect(ox + a * 6, oy + b * 6, 5, 5); }
			}
		}
		g.setColor(Color.WHITE); g.drawString("Diagnostic outlines mark replaced blocks. No tint is applied in-game.", 12, 860);
		g.dispose(); ImageIO.write(image, "png", Path.of("crack-pattern-preview.png").toFile());
	}
	private record Point(int a, int b) {}
}
