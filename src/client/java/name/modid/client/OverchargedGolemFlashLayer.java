package name.modid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import name.modid.OverchargedGolemEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class OverchargedGolemFlashLayer extends GeoRenderLayer<OverchargedGolemEntity> {
	private static final ResourceLocation WHITE_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

	public OverchargedGolemFlashLayer(GeoRenderer<OverchargedGolemEntity> renderer) {
		super(renderer);
	}

	@Override
	public void render(
		PoseStack poseStack,
		OverchargedGolemEntity golem,
		BakedGeoModel model,
		RenderType renderType,
		MultiBufferSource bufferSource,
		VertexConsumer buffer,
		float partialTick,
		int packedLight,
		int packedOverlay
	) {
		if (golem.getDeathFlashProgress() <= 0.0F) {
			return;
		}
		RenderType flashRenderType = RenderType.entityTranslucent(WHITE_TEXTURE);
		getRenderer().reRender(
			model,
			poseStack,
			bufferSource,
			golem,
			flashRenderType,
			bufferSource.getBuffer(flashRenderType),
			partialTick,
			packedLight,
			OverlayTexture.NO_OVERLAY,
			0xFFFFFFFF
		);
	}
}
