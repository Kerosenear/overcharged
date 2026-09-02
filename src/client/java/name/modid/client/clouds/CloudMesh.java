package name.modid.client.clouds;

import java.util.Arrays;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CancellationException;

/** World-aligned overlapping LOD grids. Shader ownership, not recentering, selects visible detail. */
public final class CloudMesh {
    public static final int ANCHOR_STEP = 48;
    public static final int RADIUS = 4608;
    public static final float FADE_START = 2800, FADE_END = 4096;
    public static final float LOD0_START = 576, LOD0_END = 768;
    public static final float LOD1_START = 1536, LOD1_END = 2048;
    public static final int FLOATS_PER_QUAD = 15; // Four XYZ positions, brightness, LOD, reference altitude.
    private static final int[] STEPS = {12, 48, 192};
    private static final int[] OUTER = {864, 2304, RADIUS};
    private static final int[] INNER = {0, 432, 1344};
    public record Request(int x, int z, boolean fast, CloudField.State state) {}
    public record Result(Request request, float[] faces, int sampledCells, double buildMillis) {
        public int quads() { return faces.length / FLOATS_PER_QUAD; }
    }
    private float[] faces = new float[65536];
    private int used, sampled, tier;

    public static int anchor(double position) { return (int) (Math.floor(position / ANCHOR_STEP) * ANCHOR_STEP); }

    /** POSITION_TEX_COLOR's 24-byte layout, packed on the worker, with no GL/native allocations. */
    public static byte[] packVertices(Result mesh) {
        ByteBuffer bytes = ByteBuffer.allocate(mesh.quads() * 4 * 24).order(ByteOrder.nativeOrder());
        float[] faces = mesh.faces;
        for (int i = 0; i < faces.length; i += FLOATS_PER_QUAD) {
            if ((i & 4095) == 0 && Thread.currentThread().isInterrupted()) throw new CancellationException();
            byte shade = (byte) (faces[i + 12] * 255);
            for (int v = 0; v < 12; v += 3) {
                bytes.putFloat(faces[i + v]).putFloat(faces[i + v + 1]).putFloat(faces[i + v + 2]);
                bytes.putFloat(faces[i + 13]).putFloat(faces[i + 14]);
                bytes.put(shade).put(shade).put(shade).put((byte) 204);
            }
        }
        return bytes.array();
    }

    /** Complementary weights, shared with the fragment shader. */
    public static double lodWeight(int tier, double distance) {
        double near = CloudField.smooth((distance - LOD0_START) / (LOD0_END - LOD0_START));
        double far = CloudField.smooth((distance - LOD1_START) / (LOD1_END - LOD1_START));
        return tier == 0 ? 1 - near : tier == 1 ? near * (1 - far) : far;
    }

    public static Result build(Request request) {
        long start = System.nanoTime();
        CloudMesh mesh = new CloudMesh();
        for (int tier = 0; tier < STEPS.length; tier++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException();
            mesh.tier = tier;
            mesh.grid(request, tier);
        }
        return new Result(request, Arrays.copyOf(mesh.faces, mesh.used), mesh.sampled, (System.nanoTime() - start) / 1_000_000.0);
    }

    private void grid(Request request, int tier) {
        int step = STEPS[tier] * (request.fast ? 2 : 1);
        int outer = OUTER[tier], inner = INNER[tier];
        int originX = Math.floorDiv(request.x - outer, step) * step;
        int originZ = Math.floorDiv(request.z - outer, step) * step;
        int size = (outer * 2 + step - 1) / step + 1;
        int stride = size + 2; // Halo provides real neighbours; no artificial overlapping skirts.
        int[] bottoms = new int[stride * stride], tops = new int[stride * stride];
        for (int z = -1; z <= size; z++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException();
            for (int x = -1; x <= size; x++) {
                double wx = originX + (x + .5) * step, wz = originZ + (z + .5) * step;
                double distance = Math.hypot(wx - request.x, wz - request.z);
                if (distance > outer + step * 3 || distance < inner - step * 3) continue;
                CloudField.Column column = CloudField.column(wx, wz, request.state);
                int index = (z + 1) * stride + x + 1;
                bottoms[index] = column.bottom(); tops[index] = column.top(); sampled++;
            }
        }
        boolean[] visible = new boolean[stride * stride];
        for (int z = 0; z < size; z++) for (int x = 0; x < size; x++) {
            double dx = originX + (x + .5) * step - request.x, dz = originZ + (z + .5) * step - request.z;
            double distance = Math.hypot(dx, dz);
            // Include every cell intersecting the padded ring, not only cells whose centre lies in it.
            visible[(z + 1) * stride + x + 1] = distance <= outer + step * .708 && distance >= inner - step * .708;
        }
        float localX = originX - request.x, localZ = originZ - request.z;
        horizontal(bottoms, tops, visible, size, stride, step, localX, localZ, false);
        horizontal(bottoms, tops, visible, size, stride, step, localX, localZ, true);
        for (int z = 0; z < size; z++) for (int x = 0; x < size; x++) {
            int i = (z + 1) * stride + x + 1;
            if (!visible[i] || tops[i] == bottoms[i]) continue;
            float x0 = localX + x * step, z0 = localZ + z * step;
            for (int side = 0; side < 4; side++) {
                int neighbour = i + (side == 0 ? -1 : side == 1 ? 1 : side == 2 ? -stride : stride);
                // Subtract the occupied interval, exposing both lower and upper terraces.
                if (tops[neighbour] == bottoms[neighbour]) side(x0, z0, step, bottoms[i], tops[i], side);
                else {
                    side(x0, z0, step, bottoms[i], Math.min(tops[i], bottoms[neighbour]), side);
                    side(x0, z0, step, Math.max(bottoms[i], tops[neighbour]), tops[i], side);
                }
            }
        }
    }

    private void horizontal(int[] bottoms, int[] tops, boolean[] visible, int size, int stride, int step,
        float ox, float oz, boolean top) {
        boolean[] done = new boolean[bottoms.length];
        int[] levels = top ? tops : bottoms;
        for (int z = 0; z < size; z++) for (int x = 0; x < size; x++) {
            int i = (z + 1) * stride + x + 1, level = levels[i];
            if (!matches(bottoms, tops, levels, visible, done, i, level)) continue;
            int width = 1, depth = 1;
            while (width < 8 && x + width < size && matches(bottoms, tops, levels, visible, done, i + width, level)) width++;
            outer: while (depth < 8 && z + depth < size) {
                for (int dx = 0; dx < width; dx++) if (!matches(bottoms, tops, levels, visible, done, i + depth * stride + dx, level)) break outer;
                depth++;
            }
            for (int dz = 0; dz < depth; dz++) Arrays.fill(done, i + dz * stride, i + dz * stride + width, true);
            float x0 = ox + x * step, x1 = x0 + width * step, z0 = oz + z * step, z1 = z0 + depth * step;
            if (top) quad(x0, level, z0, x0, level, z1, x1, level, z1, x1, level, z0, 1);
            else quad(x0, level, z1, x0, level, z0, x1, level, z0, x1, level, z1, .70f);
        }
    }

    private static boolean matches(int[] bottoms, int[] tops, int[] levels, boolean[] visible, boolean[] done, int i, int value) {
        return visible[i] && !done[i] && tops[i] > bottoms[i] && levels[i] == value;
    }
    private void side(float x, float z, float step, float bottom, float top, int side) {
        if (top <= bottom) return;
        float x1 = x + step, z1 = z + step;
        if (side == 0) quad(x, bottom, z, x, bottom, z1, x, top, z1, x, top, z, .90f);
        if (side == 1) quad(x1, bottom, z1, x1, bottom, z, x1, top, z, x1, top, z1, .90f);
        if (side == 2) quad(x1, bottom, z, x, bottom, z, x, top, z, x1, top, z, .80f);
        if (side == 3) quad(x, bottom, z1, x1, bottom, z1, x1, top, z1, x, top, z1, .80f);
    }
    private void quad(float ax, float ay, float az, float bx, float by, float bz,
        float cx, float cy, float cz, float dx, float dy, float dz, float shade) {
        if (used + FLOATS_PER_QUAD > faces.length) faces = Arrays.copyOf(faces, faces.length * 2);
        faces[used++] = ax; faces[used++] = ay; faces[used++] = az;
        faces[used++] = bx; faces[used++] = by; faces[used++] = bz;
        faces[used++] = cx; faces[used++] = cy; faces[used++] = cz;
        faces[used++] = dx; faces[used++] = dy; faces[used++] = dz;
        faces[used++] = shade; faces[used++] = tier;
        faces[used++] = 0; // Reference plane of the single cloud layer.
    }
}
