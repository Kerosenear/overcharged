package name.modid.client.clouds;

import java.util.Arrays;
import java.util.EnumSet;

/** Pure geometry/weather regression checks; no window, GPU or saved world is touched. */
public final class CloudChecks {
	public static void main(String[] args) {
		weather();
		initialSky();
		geometry();
		lodAndLighting();
		System.out.println("Cloud checks passed.");
	}

	private static void weather() {
		EnumSet<CloudField.Preset> found = EnumSet.noneOf(CloudField.Preset.class);
		for (long period = -100; period < 100; period++) {
			found.add(CloudField.presetAt(period));
			CloudField.State before = CloudField.stateAt(period * CloudField.STATE_TICKS - 1, 0, 0, null);
			CloudField.State after = CloudField.stateAt(period * CloudField.STATE_TICKS, 0, 0, null);
			check(Math.abs(before.threshold() - after.threshold()) < .000001, "Sky jumps at period boundary");
		}
		check(found.size() == CloudField.Preset.values().length, "Automatic sky does not reach every preset");
		double minimum = 1, maximum = 0;
		for (CloudField.Preset preset : CloudField.Preset.values()) {
			int low = 0, wet = 0, peak = 0, totalThickness = 0;
			java.util.Set<Integer> bottoms = new java.util.HashSet<>();
			CloudField.State dry = CloudField.stateAt(12345, 0, 0, preset);
			CloudField.State rain = CloudField.stateAt(12345, 1, 0, preset);
			for (int z = -100; z < 100; z++) for (int x = -100; x < 100; x++) {
				int height = CloudField.height(x * 36, z * 36, dry);
				check(height >= 0 && height <= 224 && height % 4 == 0, "Invalid block terrace");
				if (height > 0) {
					low++; totalThickness += height;
					bottoms.add(CloudField.column(x * 36, z * 36, dry).bottom());
				}
				peak = Math.max(peak, height);
				if (CloudField.height(x * 36, z * 36, rain) > 0) wet++;
			}
			double coverage = low / 40000.0;
			minimum = Math.min(minimum, coverage); maximum = Math.max(maximum, coverage);
			check(wet > low || wet > 36000, "Rain loses cloud cover for " + preset);
			check(wet > 34000, "Rain cover is too broken");
			if (preset == CloudField.Preset.CUMULUS) check(totalThickness / low >= 60, "Cumulus are still thin skins");
			if (preset == CloudField.Preset.CIRRUS) check(coverage > .2 && peak <= 12, "Single-layer cirrus lost their thin visible shape");
			if (preset == CloudField.Preset.OVERCAST) check(bottoms.size() >= 8, "Overcast still has a flat ceiling");
			System.out.printf(java.util.Locale.ROOT, "%s: coverage %.1f%%, rain %.1f%%, thickness avg %.1f / max %d, %d bottom levels%n",
				preset.id, coverage * 100, wet / 400.0, totalThickness / (double)low, peak, bottoms.size());
		}
		check(minimum < .02 && maximum > .85, "Clear weather has insufficient coverage range");
		CloudField.State storm = CloudField.stateAt(0, 1, 1, CloudField.Preset.CLEAR);
		CloudField.State rain = CloudField.stateAt(0, 1, 0, CloudField.Preset.CUMULUS);
		check(storm.thickness() >= rain.thickness() * 2, "Storm is not thicker than rain");
	}

	private static void initialSky() {
		var initial = CloudField.stateAt(0, 0, 0, null);
		for (int ticks : new int[]{1, 60, 600, 1200, 2399, 2400, 8399}) {
			check(initial.equals(CloudField.stateAt(ticks, 0, 0, null)), "New world builds its sky up from empty");
		}
		for (int x : new int[]{-2048, 0, 2048}) {
			var mesh = CloudMesh.build(new CloudMesh.Request(x, 0, false, initial));
			check(mesh.quads() > 1000, "Initial sky is empty near spawn");
		}
		check(!initial.equals(CloudField.stateAt(1200, 1, 1, null)), "Initial sky ignores existing weather");
		check(CloudField.stateAt(1200, 0, 0, CloudField.Preset.CLEAR).equals(CloudField.Preset.CLEAR.state()),
			"Initial sky overrides explicit preview");
		System.out.println("PASS: complete initial sky at multiple spawn regions, no startup weather ramp; rain and previews retained.");
	}

	private static void geometry() {
		check(CloudMesh.anchor(-.01) == -48 && CloudMesh.anchor(47.9) == 0, "Negative-coordinate anchor seam");
		check(CloudMesh.RADIUS - CloudMesh.ANCHOR_STEP > CloudMesh.FADE_END, "Visible outer square at anchor boundary");
		for (CloudField.Preset preset : CloudField.Preset.values()) {
			CloudMesh.Result fancy = null;
			for (boolean fast : new boolean[] {false, true}) {
				var request = new CloudMesh.Request(-384, 192, fast, preset.state());
				CloudMesh.Result result = CloudMesh.build(request);
				check(Arrays.equals(result.faces(), CloudMesh.build(request).faces()), "Mesh is not deterministic");
				check(result.sampledCells() <= 30000, "Extra cloud layer or unbounded sampling: " + result.sampledCells());
				check(result.quads() < 90000, "Excessive quad budget: " + result.quads());
				validateFaces(result.faces());
				check(CloudMesh.packVertices(result).length == result.quads() * 96, "Packed vertex stride/count mismatch");
				if (fast) {
					check(result.sampledCells() < fancy.sampledCells() / 3, "Fast mode sampling did not scale");
				} else fancy = result;
				System.out.printf(java.util.Locale.ROOT, "%s %s: %d quads, %d cells, %.2f ms worker build%n",
					preset.id, fast ? "fast" : "fancy", result.quads(), result.sampledCells(), result.buildMillis());
			}
		}
		// Large positive/negative world coordinates must still produce small, finite GPU-local vertices.
		var edge = CloudMesh.build(new CloudMesh.Request(CloudMesh.anchor(29_999_000), CloudMesh.anchor(-29_999_000), false,
			CloudField.stateAt(Long.MAX_VALUE / 2, 1, 1, null)));
		validateFaces(edge.faces());
		check(edge.quads() < 90000, "Storm at world boundary exceeds geometry budget");
	}

	private static void validateFaces(float[] faces) {
		check(faces.length % CloudMesh.FLOATS_PER_QUAD == 0, "Truncated quad");
		for (int i = 0; i < faces.length; i += CloudMesh.FLOATS_PER_QUAD) {
			check(faces[i + 14] == 0, "Unexpected upper cloud layer");
			for (int j = 0; j < 12; j++) check(Float.isFinite(faces[i + j]) && Math.abs(faces[i + j]) <= CloudMesh.RADIUS + 768, "Invalid vertex");
			float ax = faces[i + 3] - faces[i], ay = faces[i + 4] - faces[i + 1], az = faces[i + 5] - faces[i + 2];
			float bx = faces[i + 6] - faces[i], by = faces[i + 7] - faces[i + 1], bz = faces[i + 8] - faces[i + 2];
			float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
			check(Math.abs(nx) + Math.abs(ny) + Math.abs(nz) > 0, "Degenerate quad");
			int axes = (nx == 0 ? 0 : 1) + (ny == 0 ? 0 : 1) + (nz == 0 ? 0 : 1);
			check(axes == 1, "Non-block face");
			if (faces[i + 12] == 1f) check(ny > 0, "Top winding inverted");
			if (faces[i + 12] == .70f) check(ny < 0, "Bottom winding inverted");
		}
	}

	private static void lodAndLighting() {
		for (int distance = 0; distance < 5000; distance++) {
			double sum = 0;
			for (int tier = 0; tier < 3; tier++) {
				double weight = CloudMesh.lodWeight(tier, distance);
				check(weight >= 0 && weight <= 1, "Invalid LOD opacity");
				check(Math.abs(weight - CloudMesh.lodWeight(tier, distance + .1)) < .002, "Abrupt LOD transition");
				sum += weight;
			}
			check(Math.abs(sum - 1) < 1e-9, "LOD gap/overlap in blend weights");
		}
		check(CloudMesh.lodWeight(0, 576) == 1, "Full resolution ends too early");
		double clear = 0, overcast = 0;
		for (int i = 0; i < 30; i++) {
			clear += CloudField.skyOcclusion(i * 96, -i * 128, -128, CloudField.Preset.CLEAR.state());
			overcast += CloudField.skyOcclusion(i * 96, -i * 128, -128, CloudField.Preset.OVERCAST.state());
			check(CloudField.skyOcclusion(i * 96, -i * 128, 400, CloudField.Preset.OVERCAST.state()) == 0,
				"Clouds darken the world above their tops");
		}
		check(clear / 30 < .02 && overcast / 30 > .55, "Cloud types do not produce distinct daylight");
		double clearCover = 0, overcastCover = 0;
		for (int i = 0; i < 30; i++) {
			var below = CloudField.sampleSky(i * 96, -i * 128, -128, CloudField.Preset.OVERCAST.state());
			var above = CloudField.sampleSky(i * 96, -i * 128, 400, CloudField.Preset.OVERCAST.state());
			check(below.coverage() == above.coverage(), "Cloud colour changes when flying above their tops");
			overcastCover += below.coverage();
			clearCover += CloudField.sampleSky(i * 96, -i * 128, -128, CloudField.Preset.CLEAR.state()).coverage();
		}
		float clearColor = CloudField.colorMultiplier(clearCover / 30, 0);
		float overcastColor = CloudField.colorMultiplier(overcastCover / 30, 0);
		check(clearColor > .98 && overcastColor < .72, "Dense clouds are still as bright as clear-weather clouds");
		for (int i = 0; i <= 100; i++) {
			double cover = i / 100.0;
			check(CloudField.colorMultiplier(cover, 0) >= CloudField.colorMultiplier(cover + .01, 0), "Coverage brightens clouds");
			check(CloudField.colorMultiplier(cover, 1) <= CloudField.colorMultiplier(cover, 0), "Thunder brightens clouds");
		}
		System.out.printf(java.util.Locale.ROOT, "Cloud colour: clear %.3f, overcast %.3f; altitude-independent coverage.%n", clearColor, overcastColor);
		System.out.printf(java.util.Locale.ROOT, "Lighting: clear occlusion %.3f, overcast %.3f; smooth LOD weights verified.%n", clear / 30, overcast / 30);
	}

	private static void check(boolean condition, String message) {
		if (!condition) throw new AssertionError(message);
	}
}
