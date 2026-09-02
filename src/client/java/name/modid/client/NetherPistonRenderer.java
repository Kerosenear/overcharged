package name.modid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import name.modid.NetherPistonBlockEntity;
import name.modid.NetherPistonCycle;
import name.modid.NetherPistonVfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class NetherPistonRenderer implements BlockEntityRenderer<NetherPistonBlockEntity> {
	private static final RenderType TOP = texture("block/nether_piston_top"), SIDE = texture("block/nether_piston_side"), INNER = texture("block/nether_piston_inner");
	private static final RenderType SPARK = RenderType.entityTranslucentEmissive(ResourceLocation.fromNamespaceAndPath("overcharged","textures/particle/nether_piston_01.png"));
	public NetherPistonRenderer(BlockEntityRendererProvider.Context context) {}
	private static RenderType texture(String name) { return RenderType.entityCutout(ResourceLocation.fromNamespaceAndPath("overcharged","textures/"+name+".png")); }
	@Override public int getViewDistance() { return NetherPistonVfx.VIEW_DISTANCE; }
	@Override public boolean shouldRenderOffScreen(NetherPistonBlockEntity block) { return true; }
	@Override public void render(NetherPistonBlockEntity block,float partial,PoseStack stack,MultiBufferSource buffers,int light,int overlay) {
		if (block.getLevel()==null) return;
		double now = block.getLevel().getGameTime()+partial;
		double extension = NetherPistonCycle.extension(block.firedAt(),now);
		float strength = NetherPistonCycle.visibility(block.firedAt(),now);
		int headLight = strength>.01 ? LightTexture.FULL_BRIGHT : light;
		// A quarter-block cap rises quickly, pauses, then retracts over a stem.
		box(stack,buffers,0,.75+extension,0,1,1+extension,1,headLight,TOP,INNER,SIDE,0,.25f);
		if (extension>0) box(stack,buffers,.375,.75,.375,.625,.75+extension,.625,light,INNER,INNER,INNER,0,1);
		if (!BlockVfxSprites.claim("nether_piston",24)) return;
		var mc = Minecraft.getInstance(); var camera = mc.gameRenderer.getMainCamera();
		var axes = BlockVfxSprites.Axes.camera(camera.rotation()); var buffer = buffers.getBuffer(SPARK);
		double distance = camera.getPosition().distanceTo(Vec3.atCenterOf(block.getBlockPos()));
		int stride = distance>48 ? 3 : distance>24 ? 2 : 1;
		if (mc.options.particles().get()==ParticleStatus.DECREASED) stride = Math.max(2,stride);
		if (mc.options.particles().get()==ParticleStatus.MINIMAL) stride = Math.max(4,stride);
		double ticks = block.getLevel().getGameTime()%72000+partial; long seed = block.getBlockPos().asLong();
		for (int ring=0;ring<NetherPistonVfx.RINGS;ring++) for (int i=0;i<NetherPistonVfx.count(ring);i+=stride)
			draw(buffer,stack,axes,NetherPistonVfx.ring(ring,i,ticks,seed),strength);
		for (int i=0;i<NetherPistonVfx.EMISSIONS;i+=stride) draw(buffer,stack,axes,NetherPistonVfx.emission(i,ticks,seed),1f);
	}
	private static void draw(VertexConsumer b,PoseStack s,BlockVfxSprites.Axes axes,NetherPistonVfx.Sprite p,float fade) {
		BlockVfxSprites.draw(b,s.last(),axes,p.x(),p.y(),p.z(),p.size(),p.alpha()*fade,p.roll(),p.brightness());
	}
	private static void box(PoseStack s,MultiBufferSource buffers,double x0,double y0,double z0,double x1,double y1,double z1,int light,
		RenderType top,RenderType bottom,RenderType side,float v0,float v1) {
		face(buffers.getBuffer(top),s,light,0,1,0,0,1,new double[][]{{x0,y1,z0},{x0,y1,z1},{x1,y1,z1},{x1,y1,z0}});
		face(buffers.getBuffer(bottom),s,light,0,-1,0,0,1,new double[][]{{x0,y0,z1},{x0,y0,z0},{x1,y0,z0},{x1,y0,z1}});
		var b = buffers.getBuffer(side);
		face(b,s,light,0,0,-1,v0,v1,new double[][]{{x1,y0,z0},{x0,y0,z0},{x0,y1,z0},{x1,y1,z0}});
		face(b,s,light,0,0,1,v0,v1,new double[][]{{x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}});
		face(b,s,light,-1,0,0,v0,v1,new double[][]{{x0,y0,z0},{x0,y0,z1},{x0,y1,z1},{x0,y1,z0}});
		face(b,s,light,1,0,0,v0,v1,new double[][]{{x1,y0,z1},{x1,y0,z0},{x1,y1,z0},{x1,y1,z1}});
	}
	private static void face(VertexConsumer b,PoseStack s,int light,float nx,float ny,float nz,float v0,float v1,double[][] p) {
		float[] u = {0,1,1,0}, v = {v1,v1,v0,v0};
		for (int i=0;i<4;i++) b.addVertex(s.last(),(float)p[i][0],(float)p[i][1],(float)p[i][2]).setColor(1f,1f,1f,1f)
			.setUv(u[i],v[i]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(s.last(),nx,ny,nz);
	}
}
