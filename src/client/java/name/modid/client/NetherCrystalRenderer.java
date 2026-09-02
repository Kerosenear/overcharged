package name.modid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import name.modid.NetherCrystalBlockEntity;
import name.modid.NetherCrystalVfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Analytic sprite particles: always filled, smooth at partial ticks, no warm-up
 * after chunk reload. Only the renderer knows about the client. */
public final class NetherCrystalRenderer implements BlockEntityRenderer<NetherCrystalBlockEntity> {
	private static final RenderType SPRITE = RenderType.entityTranslucentEmissive(ResourceLocation.fromNamespaceAndPath(
		"overcharged","textures/particle/nether_crystal.png"));
	public NetherCrystalRenderer(BlockEntityRendererProvider.Context context) {}
	@Override public boolean shouldRenderOffScreen(NetherCrystalBlockEntity block) { return true; }
	@Override public int getViewDistance() { return NetherCrystalVfx.VIEW_DISTANCE; }
	@Override public boolean shouldRender(NetherCrystalBlockEntity block, Vec3 camera) {
		var p = block.getBlockPos();
		double y = Math.max(p.getY(),Math.min(p.getY()+NetherCrystalVfx.ORB_Y,camera.y));
		return camera.distanceToSqr(new Vec3(p.getX()+.5,y,p.getZ()+.5)) < getViewDistance()*getViewDistance();
	}
	@Override public void render(NetherCrystalBlockEntity block,float partial,PoseStack stack,MultiBufferSource buffers,int light,int overlay) {
		if (block.getLevel() == null || !BlockVfxSprites.claim(NetherCrystalVfx.MAX_VISIBLE)) return;
		var mc = Minecraft.getInstance(); var camera = mc.gameRenderer.getMainCamera();
		var axes = BlockVfxSprites.Axes.camera(camera.rotation());
		// Use a local period to retain sub-tick precision even in very old worlds.
		double ticks = block.getLevel().getGameTime()%72000 + partial;
		long particleSeed = block.getBlockPos().asLong();
		double seed = (block.getBlockPos().asLong() & 65535)*.001;
		double distance = camera.getPosition().distanceTo(Vec3.atCenterOf(block.getBlockPos()));
		int stride = distance > 256 ? 6 : distance > 128 ? 4 : distance > 64 ? 3 : distance > 40 ? 2 : 1;
		if (mc.options.particles().get() == ParticleStatus.DECREASED) stride = Math.max(stride,2);
		if (mc.options.particles().get() == ParticleStatus.MINIMAL) stride = Math.max(stride,4);
		var buffer = buffers.getBuffer(SPRITE);
		for (int lane=0;lane<4;lane++) for (int i=0;i<NetherCrystalVfx.SAMPLES_PER_STRAND;i+=stride) {
			var particle = NetherCrystalVfx.strandParticle(lane,i,ticks,particleSeed); var p = particle.point();
			BlockVfxSprites.drawFrame(buffer,stack.last(),axes,p.x(),p.y(),p.z(),p.size(),particle.alpha(),particle.roll(),
				NetherCrystalVfx.brightness(lane,i,particleSeed),NetherCrystalVfx.animationFrame(ticks,lane,i,particleSeed),NetherCrystalVfx.FRAME_COUNT);
		}
		for (int lane=0;lane<4;lane++) for (int i=0;i<NetherCrystalVfx.EMISSIONS_PER_STRAND;i+=stride) {
			var particle = NetherCrystalVfx.emission(lane,i,ticks,particleSeed); var p = particle.point();
			BlockVfxSprites.drawFrame(buffer,stack.last(),axes,p.x(),p.y(),p.z(),p.size(),particle.alpha(),particle.roll(),
				NetherCrystalVfx.brightness(lane+4,i,particleSeed),NetherCrystalVfx.animationFrame(ticks,lane+4,i,particleSeed),NetherCrystalVfx.FRAME_COUNT);
		}
		for (int i=0;i<NetherCrystalVfx.ORB_MOTES;i+=stride) {
			var p = NetherCrystalVfx.mote(i,ticks); float alpha = (float)(1-NetherCrystalVfx.moteProgress(i,ticks));
			BlockVfxSprites.drawFrame(buffer,stack.last(),axes,p.x(),p.y(),p.z(),p.size(),alpha,0,
				NetherCrystalVfx.brightness(8,i,particleSeed),NetherCrystalVfx.animationFrame(ticks,8,i,particleSeed),NetherCrystalVfx.FRAME_COUNT);
		}
		orb(stack,buffers,ticks,seed,stride);
	}
	private static void orb(PoseStack stack,MultiBufferSource buffers,double ticks,double seed,int stride) {
		stack.pushPose(); stack.translate(.5,NetherCrystalVfx.ORB_Y,.5);
		var buffer = buffers.getBuffer(RenderType.dragonRays());
		float pulse = (float)(1+.06*Math.sin(ticks*.05+seed));
		int rings=10, slices=16;
		for (int layer=0;layer<2;layer++) {
			float radius = (float)NetherCrystalVfx.ORB_RADIUS*pulse*(layer == 0 ? .75f : 1f);
			float alpha = layer == 0 ? .42f : .13f;
			for (int y=0;y<rings;y++) for (int x=0;x<slices;x++) {
				Vector3f a=sphere(y,x,rings,slices,radius), b=sphere(y+1,x,rings,slices,radius),
					c=sphere(y+1,x+1,rings,slices,radius), d=sphere(y,x+1,rings,slices,radius);
				triangle(buffer,stack.last(),a,b,c,alpha,alpha,alpha);
				triangle(buffer,stack.last(),a,c,d,alpha,alpha,alpha);
			}
		}
		// Same additive triangle render pipeline as the dragon death rays, with
		// persistent gentle motion and cold green, not the death timer/white flash.
		for (int i=0;i<NetherCrystalVfx.RAYS;i+=stride > 2 ? 2 : 1) {
			stack.pushPose();
			stack.mulPose(new Quaternionf().rotationXYZ((float)(i*1.719+ticks*.002),
				(float)(i*2.399+ticks*.003),(float)(i*.739+Math.sin(ticks*.009+i)*.12)));
			float length=(float)(2.7+2.0*(.5+.5*Math.sin(i*3.71+ticks*.018))), width=.30f;
			Vector3f center=new Vector3f(), a=new Vector3f(-width,length,-width*.5f),
				b=new Vector3f(width,length,-width*.5f), c=new Vector3f(0,length,width);
			triangle(buffer,stack.last(),center,a,b,.5f,0,0);
			triangle(buffer,stack.last(),center,b,c,.5f,0,0);
			triangle(buffer,stack.last(),center,c,a,.5f,0,0);
			stack.popPose();
		}
		stack.popPose();
	}
	private static Vector3f sphere(int ring,int slice,int rings,int slices,float radius) {
		double latitude=Math.PI*ring/rings, longitude=2*Math.PI*slice/slices;
		return new Vector3f((float)(Math.sin(latitude)*Math.cos(longitude))*radius,(float)Math.cos(latitude)*radius,
			(float)(Math.sin(latitude)*Math.sin(longitude))*radius);
	}
	private static void triangle(VertexConsumer b,PoseStack.Pose pose,Vector3f a,Vector3f c,Vector3f d,float aa,float ca,float da) {
		color(b,pose,a,aa); color(b,pose,c,ca); color(b,pose,d,da);
	}
	private static void color(VertexConsumer b,PoseStack.Pose pose,Vector3f v,float alpha) {
		int rgb=NetherCrystalVfx.COLOR;
		b.addVertex(pose,v).setColor(((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,alpha);
	}
}
