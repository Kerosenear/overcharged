package name.modid.client.clouds;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/** Resolve the nearest cloud in its own linear depth buffer, then composite once against terrain. */
final class CloudRenderPipeline {
    static final float DEPTH_RANGE = 16384;
    private ShaderInstance clouds, composite;
    private TextureTarget target;
    private VertexBuffer screen;

    record Mesh(VertexBuffer buffer, CloudMesh.Request request, int quads) implements AutoCloseable {
        @Override public void close() { if (buffer != null) buffer.close(); }
    }

    void registerShaders() {
        CoreShaderRegistrationCallback.EVENT.register(context -> {
            context.register(ResourceLocation.fromNamespaceAndPath("overcharged", "block_clouds"),
                DefaultVertexFormat.POSITION_TEX_COLOR, shader -> clouds = shader);
            context.register(ResourceLocation.fromNamespaceAndPath("overcharged", "cloud_composite"),
                DefaultVertexFormat.POSITION_TEX, shader -> composite = shader);
        });
    }

    boolean ready() { return clouds != null && composite != null; }

    void render(WorldRenderContext context, Mesh previous, Mesh current, float blend,
        double windX, double windZ, float cloudHeight, float darken) {
        Minecraft client = Minecraft.getInstance();
        var main = client.getMainRenderTarget();
        if (target == null || target.width != main.width || target.height != main.height) {
            if (target != null) target.destroyBuffers();
            target = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            // Vanilla requests an unsized depth format; explicitly require 24 bits for stable distant faces.
            RenderSystem.bindTexture(target.getDepthTextureId());
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24,
                main.width, main.height, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, null);
            RenderSystem.bindTexture(0);
            target.setClearColor(0, 0, 0, 0);
        }
        if (screen == null) makeScreen();
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
        var color = context.world().getCloudColor(partial);
        var sky = context.world().getSkyColor(context.camera().getPosition(), partial);
        clouds.safeGetUniform("CloudColor").set((float) color.x * darken, (float) color.y * darken, (float) color.z * darken);
        clouds.safeGetUniform("SkyColor").set((float) sky.x, (float) sky.y, (float) sky.z);
        clouds.safeGetUniform("CloudFade").set(CloudMesh.FADE_START, CloudMesh.FADE_END);
        clouds.safeGetUniform("LodRanges").set(CloudMesh.LOD0_START, CloudMesh.LOD0_END, CloudMesh.LOD1_START, CloudMesh.LOD1_END);
        clouds.safeGetUniform("DepthRange").set(DEPTH_RANGE);
        clouds.safeGetUniform("MeshBlend").set(blend);
        FogRenderer.levelFogColor();
        // Only our offscreen projection is extended. Terrain keeps its original depth convention.
        float near = .05f;
        Matrix4f projection = new Matrix4f(context.projectionMatrix())
            .m22(-(DEPTH_RANGE + near) / (DEPTH_RANGE - near))
            .m32(-2 * DEPTH_RANGE * near / (DEPTH_RANGE - near));
        try {
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.disableCull();
            // Unblended RGBA stores only the nearest face, so no sorting or depth prepass is needed.
            RenderSystem.disableBlend();
            draw(context, projection, previous, 0, windX, windZ, cloudHeight);
            draw(context, projection, current, 1, windX, windZ, cloudHeight);
            VertexBuffer.unbind();
            main.bindWrite(true);
            RenderType type = RenderType.clouds();
            type.setupRenderState(); // Includes vanilla's Fabulous clouds target.
            try {
                composite.setSampler("CloudSampler", target.getColorTextureId());
                composite.setSampler("CloudDepthSampler", target.getDepthTextureId());
                composite.safeGetUniform("DepthRange").set(DEPTH_RANGE);
                composite.safeGetUniform("SceneProjection").set(context.projectionMatrix().m22(), context.projectionMatrix().m32());
                screen.bind();
                screen.drawWithShader(new Matrix4f(), new Matrix4f(), composite);
            } finally { type.clearRenderState(); }
        } finally {
            VertexBuffer.unbind();
            main.bindWrite(true);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private void draw(WorldRenderContext context, Matrix4f projection, Mesh mesh, int role,
        double windX, double windZ, float height) {
        if (mesh == null || mesh.buffer == null) return;
        var camera = context.camera().getPosition();
        clouds.safeGetUniform("CloudOffset").set((float) (mesh.request.x() - windX - camera.x),
            (float) (height + .33 - camera.y), (float) (mesh.request.z() - windZ - camera.z));
        clouds.safeGetUniform("MeshRole").set(role);
        mesh.buffer.bind();
        mesh.buffer.drawWithShader(context.positionMatrix(), projection, clouds);
    }

    private void makeScreen() {
        var builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        builder.addVertex(-1, -1, 0).setUv(0, 0);
        builder.addVertex(1, -1, 0).setUv(1, 0);
        builder.addVertex(1, 1, 0).setUv(1, 1);
        builder.addVertex(-1, 1, 0).setUv(0, 1);
        screen = new VertexBuffer(VertexBuffer.Usage.STATIC);
        screen.bind();
        try { screen.upload(builder.buildOrThrow()); } finally { VertexBuffer.unbind(); }
    }

    void close() {
        if (target != null) { target.destroyBuffers(); target = null; }
        if (screen != null) { screen.close(); screen = null; }
    }
}
