package name.modid.client.clouds;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import name.modid.Overcharged;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.lwjgl.system.MemoryUtil;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** Client-only replacement; precipitation and server weather remain unchanged. */
public final class OverchargedClouds {
    private static final Logger LOGGER = LoggerFactory.getLogger("overcharged-clouds");
    private static final int UPDATE_TICKS = 60;
    private static final float TRANSITION_TICKS = 16;
    private static OverchargedClouds active;
    private final CloudRenderPipeline pipeline = new CloudRenderPipeline();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Overcharged cloud mesh");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private CloudRenderPipeline.Mesh current, previous;
    private record Prepared(CloudMesh.Request request, byte[] vertices, int quads, double buildMillis) {}
    private Future<Prepared> pending;
    private ClientLevel world;
    private CloudField.Preset preview;
    private long lastBuildTick = Long.MIN_VALUE, lastWeatherTick = Long.MIN_VALUE, lastLightTick = Long.MIN_VALUE;
    private double transitionStart;
    private boolean transitioning, atmosphereInitialized;
    private double rain, thunder, occlusion, targetOcclusion, coverage, targetCoverage;
    private double buildMillis, uploadMillis;
    private Object irisApi;
    private Method irisShaderCheck;
    private boolean shaderPackActive, failed;

    private OverchargedClouds() { discoverIris(); }

    public static void register() {
        if (!Boolean.parseBoolean(System.getProperty("overcharged.clouds", "true"))) return;
        OverchargedClouds clouds = new OverchargedClouds();
        clouds.pipeline.registerShaders();
        DimensionRenderingRegistry.registerCloudRenderer(Level.OVERWORLD, clouds::render);
        active = clouds;
        ClientTickEvents.END_CLIENT_TICK.register(clouds::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clouds.reset());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> { clouds.reset(); clouds.worker.shutdownNow(); });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            var root = literal("overchargedclouds").executes(context -> {
                context.getSource().sendFeedback(Component.literal(clouds.status()));
                return 1;
            });
            root.then(literal("auto").executes(context -> {
                clouds.setPreview(null);
                context.getSource().sendFeedback(Component.literal("Clouds: automatic sky; vanilla weather unchanged."));
                return 1;
            }));
            for (CloudField.Preset preset : CloudField.Preset.values()) root.then(literal(preset.id).executes(context -> {
                clouds.setPreview(preset);
                context.getSource().sendFeedback(Component.literal("Cloud preview: " + preset.id + ". Rain/thunder still take priority. Use /overchargedclouds auto to reset."));
                return 1;
            }));
            dispatcher.register(root);
        });
    }

    public static boolean ignoresTerrainDistance() {
        ClientLevel level = Minecraft.getInstance().level;
        return active != null && !active.shaderPackActive && level != null && level.dimension().equals(Level.OVERWORLD);
    }

    /** Visual skylight attenuation only. Block lighting and server light levels are untouched. */
    public static float skyLightMultiplier() {
        Minecraft client = Minecraft.getInstance();
        if (active == null || active.failed || active.shaderPackActive || client.level != active.world
            || client.level == null || !client.level.dimension().equals(Level.OVERWORLD)
            || client.options.cloudStatus().get() == CloudStatus.OFF) return 1;
        return (float) (1 - .32 * active.occlusion);
    }

    private void tick(Minecraft client) {
        if (world != client.level) {
            reset();
            world = client.level;
            if (world != null) { rain = world.getRainLevel(1); thunder = world.getThunderLevel(1); }
        }
        if (world == null) return;
        long ticks = world.getGameTime();
        if (ticks != lastWeatherTick) {
            long elapsed = lastWeatherTick == Long.MIN_VALUE ? 1 : Math.max(0, Math.min(200, ticks - lastWeatherTick));
            double blend = 1 - Math.exp(-elapsed / 400.0);
            rain += (world.getRainLevel(1) - rain) * blend;
            thunder += (world.getThunderLevel(1) - thunder) * blend;
            if (lastLightTick == Long.MIN_VALUE || ticks < lastLightTick || ticks - lastLightTick >= 20) {
                var entity = client.getCameraEntity();
                var camera = entity == null ? client.gameRenderer.getMainCamera().getPosition() : entity.getEyePosition();
                updateSky(camera, ticks, world.effects().getCloudHeight(),
                    CloudField.stateAt(ticks, rain, thunder, preview), !atmosphereInitialized);
            }
            double atmosphereBlend = 1 - Math.exp(-elapsed / 100.0);
            occlusion += (targetOcclusion - occlusion) * atmosphereBlend;
            coverage += (targetCoverage - coverage) * atmosphereBlend;
            lastWeatherTick = ticks;
        }
        if (irisShaderCheck != null) {
            try { shaderPackActive = (boolean) irisShaderCheck.invoke(irisApi); }
            catch (ReflectiveOperationException exception) {
                LOGGER.warn("Cannot query Iris; disabling custom clouds for this session", exception);
                shaderPackActive = true;
                irisShaderCheck = null;
            }
        }
        if (client.options.getCloudsType() == CloudStatus.OFF || shaderPackActive) releaseMesh();
    }

    private void updateSky(Vec3 camera, long ticks, float height, CloudField.State state, boolean immediate) {
        var sample = !Float.isFinite(height) ? new CloudField.SkySample(0, 0) : CloudField.sampleSky(
            camera.x + ticks * CloudField.WIND_X, camera.z + ticks * CloudField.WIND_Z, camera.y - height, state);
        targetOcclusion = sample.occlusion();
        targetCoverage = sample.coverage();
        if (immediate) { occlusion = targetOcclusion; coverage = targetCoverage; }
        atmosphereInitialized = true;
        lastLightTick = ticks;
    }

    private static Prepared prepare(CloudMesh.Request request) {
        long start = System.nanoTime();
        CloudMesh.Result mesh = CloudMesh.build(request);
        return new Prepared(request, CloudMesh.packVertices(mesh), mesh.quads(), (System.nanoTime() - start) / 1_000_000.0);
    }

    private void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (world != context.world()) tick(client);
        if (!pipeline.ready() || failed || shaderPackActive || client.options.getCloudsType() == CloudStatus.OFF) return;
        if (context.camera().getFluidInCamera() != FogType.NONE) return;
        if (context.camera().getEntity() instanceof LivingEntity living
            && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS)
                || living.hasEffect(Overcharged.ENCROACHING_DARKNESS_EFFECT))) return;
        float height = world.effects().getCloudHeight();
        if (!Float.isFinite(height)) return;
        double ticks = world.getGameTime() + (double) context.tickCounter().getGameTimeDeltaPartialTick(false);
        var camera = context.camera().getPosition();
        double windX = ticks * CloudField.WIND_X, windZ = ticks * CloudField.WIND_Z;
        int x = CloudMesh.anchor(camera.x + windX), z = CloudMesh.anchor(camera.z + windZ);
        boolean fast = client.options.getCloudsType() == CloudStatus.FAST;
        context.profiler().push("overcharged_clouds");
        try {
            long gameTime = world.getGameTime();
            if (current == null) {
                // One bounded build before the first visible frame, never a fade from an empty sky.
                // Subsequent geometry updates stay on the worker; no chunks or server data are awaited.
                if (pending != null) { pending.cancel(true); pending = null; }
                rain = world.getRainLevel(1);
                thunder = world.getThunderLevel(1);
                var state = CloudField.stateAt(gameTime, rain, thunder, preview);
                updateSky(camera, gameTime, height, state, true);
                uploadMesh(prepare(new CloudMesh.Request(x, z, fast, state)), x, z, fast, ticks);
                lastBuildTick = gameTime;
                if (failed) return;
            }
            float blend = transitioning ? (float) CloudField.smooth((ticks - transitionStart) / TRANSITION_TICKS) : 1;
            if (transitioning && (blend >= 1 || ticks < transitionStart)) finishTransition();
            if (!transitioning) collectMesh(x, z, fast, ticks);
            if (failed) return;
            blend = transitioning ? (float) CloudField.smooth((ticks - transitionStart) / TRANSITION_TICKS) : 1;
            var uploaded = current == null ? null : current.request();
            if (pending == null && !transitioning && (uploaded == null || uploaded.x() != x || uploaded.z() != z
                || uploaded.fast() != fast || lastBuildTick == Long.MIN_VALUE || gameTime < lastBuildTick
                || gameTime - lastBuildTick >= UPDATE_TICKS)) {
                var request = new CloudMesh.Request(x, z, fast, CloudField.stateAt(gameTime, rain, thunder, preview));
                if (!request.equals(uploaded)) pending = worker.submit(() -> prepare(request));
                lastBuildTick = gameTime;
            }
            // Fixed grids are padded for ordinary movement; hide stale geometry after a large teleport.
            if (current == null || Math.abs((long) current.request().x() - x) > 144
                || Math.abs((long) current.request().z() - z) > 144) return;
            pipeline.render(context, previous, current, blend, windX, windZ, height, CloudField.colorMultiplier(coverage, thunder));
        } catch (RuntimeException exception) {
            LOGGER.error("Cloud render failed; disabled until reconnect", exception);
            failed = true;
            releaseMesh();
        } finally { context.profiler().pop(); }
    }

    private void collectMesh(int x, int z, boolean fast, double ticks) {
        if (pending == null || !pending.isDone()) return;
        try {
            uploadMesh(pending.get(), x, z, fast, ticks);
        } catch (Exception exception) {
            LOGGER.error("Cloud mesh failed; disabled until reconnect", exception);
            failed = true;
        } finally { pending = null; }
    }

    private void uploadMesh(Prepared result, int x, int z, boolean fast, double ticks) {
        VertexBuffer nextBuffer = null;
        try {
            if (result.request().fast() != fast || Math.abs((long) result.request().x() - x) > 96
                || Math.abs((long) result.request().z() - z) > 96) return;
            long start = System.nanoTime();
            if (result.quads() > 0) {
                nextBuffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                nextBuffer.bind();
                // Only a bulk memory copy and GPU upload remain on the frame thread.
                try (ByteBufferBuilder bytes = new ByteBufferBuilder(result.vertices.length)) {
                    MemoryUtil.memByteBuffer(bytes.reserve(result.vertices.length), result.vertices.length).put(result.vertices);
                    var draw = new MeshData.DrawState(DefaultVertexFormat.POSITION_TEX_COLOR, result.quads * 4,
                        result.quads * 6, VertexFormat.Mode.QUADS, VertexFormat.IndexType.INT);
                    nextBuffer.upload(new MeshData(bytes.build(), draw));
                } finally { VertexBuffer.unbind(); }
            }
            boolean nearby = current != null && Math.abs((long) current.request().x() - x) <= 96
                && Math.abs((long) current.request().z() - z) <= 96;
            if (nearby) previous = current;
            else if (current != null) current.close();
            current = new CloudRenderPipeline.Mesh(nextBuffer, result.request(), result.quads());
            nextBuffer = null; // Ownership transferred.
            transitioning = nearby;
            transitionStart = ticks;
            buildMillis = result.buildMillis();
            uploadMillis = (System.nanoTime() - start) / 1_000_000.0;
        } catch (Exception exception) {
            if (nextBuffer != null) nextBuffer.close();
            LOGGER.error("Cloud mesh failed; disabled until reconnect", exception);
            failed = true;
        }
    }

    private void finishTransition() {
        if (previous != null) { previous.close(); previous = null; }
        transitioning = false;
    }

    private void setPreview(CloudField.Preset preset) {
        preview = preset;
        if (pending != null) { pending.cancel(true); pending = null; }
        lastBuildTick = lastLightTick = Long.MIN_VALUE;
    }

    private String status() {
        return String.format(Locale.ROOT, "Clouds: %s | %s | %,d quads, %d draws | build %.2f ms, upload %.2f ms | cover %.0f%%, cloud brightness %.0f%%, skylight %.0f%% | rain %.2f, thunder %.2f",
            preview == null ? "auto" : preview.id, failed ? "FAILED (see log)" : shaderPackActive ? "shader pack owns sky" : "custom",
            current == null ? 0 : current.quads(), transitioning ? 3 : 2, buildMillis, uploadMillis,
            coverage * 100, CloudField.colorMultiplier(coverage, thunder) * 100, skyLightMultiplier() * 100, rain, thunder);
    }

    private void releaseMesh() {
        if (pending != null) { pending.cancel(true); pending = null; }
        finishTransition();
        if (current != null) { current.close(); current = null; }
        pipeline.close();
        lastBuildTick = Long.MIN_VALUE;
    }

    private void reset() {
        releaseMesh();
        world = null;
        preview = null;
        failed = false;
        occlusion = targetOcclusion = coverage = targetCoverage = 0;
        atmosphereInitialized = false;
        lastWeatherTick = lastLightTick = Long.MIN_VALUE;
    }

    private void discoverIris() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) return;
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            irisApi = api.getMethod("getInstance").invoke(null);
            irisShaderCheck = api.getMethod("isShaderPackInUse");
        } catch (ReflectiveOperationException exception) {
            LOGGER.warn("Unrecognized Iris API; leaving clouds to the shader pipeline", exception);
            shaderPackActive = true;
        }
    }
}
