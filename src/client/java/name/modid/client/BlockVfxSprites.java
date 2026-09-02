package name.modid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Shared billboard drawing and frame budget for persistent block effects.
 * No particle entities, client-world scans, packets or growing particle queues. */
public final class BlockVfxSprites {
	private static int visibleEffects;
	private static final java.util.Map<String,Integer> budgets = new java.util.HashMap<>();
	private BlockVfxSprites() {}
	public static void beginFrame() { visibleEffects = 0; budgets.clear(); }
	public static boolean claim(int limit) { return visibleEffects++ < limit; }
	public static boolean claim(String type,int limit) { return budgets.merge(type,1,Integer::sum)<=limit; }
	public record Axes(Vector3f right, Vector3f up) {
		public static Axes camera(Quaternionf rotation) {
			return new Axes(new Vector3f(1,0,0).rotate(rotation),new Vector3f(0,1,0).rotate(rotation));
		}
	}
	public static void draw(VertexConsumer buffer, PoseStack.Pose pose, Axes axes,
		double x, double y, double z, float size, float alpha) {
		draw(buffer,pose,axes,x,y,z,size,alpha,0);
	}
	public static void draw(VertexConsumer buffer, PoseStack.Pose pose, Axes axes,
		double x, double y, double z, float size, float alpha, float roll) {
		draw(buffer,pose,axes,x,y,z,size,alpha,roll,1f);
	}
	public static void draw(VertexConsumer buffer, PoseStack.Pose pose, Axes axes,
		double x, double y, double z, float size, float alpha, float roll, float brightness) {
		drawUv(buffer,pose,axes,x,y,z,size,alpha,roll,brightness,0,1);
	}
	/** Draw one vertical frame from a single animated sprite sheet. */
	public static void drawFrame(VertexConsumer buffer, PoseStack.Pose pose, Axes axes,
		double x, double y, double z, float size, float alpha, float roll, float brightness, int frame, int frames) {
		if(frames<1 || frame<0 || frame>=frames) throw new IllegalArgumentException("Invalid animation frame");
		drawUv(buffer,pose,axes,x,y,z,size,alpha,roll,brightness,frame/(float)frames,(frame+1)/(float)frames);
	}
	private static void drawUv(VertexConsumer buffer, PoseStack.Pose pose, Axes axes,
		double x, double y, double z, float size, float alpha, float roll, float brightness, float v0, float v1) {
		if (alpha < .01f) return;
		float c=(float)Math.cos(roll)*size, s=(float)Math.sin(roll)*size;
		vertex(buffer,pose,axes,x,y,z,-c+s,-s-c,0,v1,alpha,brightness);
		vertex(buffer,pose,axes,x,y,z,c+s,s-c,1,v1,alpha,brightness);
		vertex(buffer,pose,axes,x,y,z,c-s,s+c,1,v0,alpha,brightness);
		vertex(buffer,pose,axes,x,y,z,-c-s,-s+c,0,v0,alpha,brightness);
	}
	private static void vertex(VertexConsumer b, PoseStack.Pose pose, Axes a, double x,double y,double z,
		float dx,float dy,float u,float v,float alpha,float brightness) {
		b.addVertex(pose,(float)x+a.right.x*dx+a.up.x*dy,(float)y+a.right.y*dx+a.up.y*dy,(float)z+a.right.z*dx+a.up.z*dy)
			.setColor(brightness,brightness,brightness,alpha).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,1,0);
	}
}
