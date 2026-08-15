package name.modid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import name.modid.EnderApparitionEntity;
import name.modid.Overcharged;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class EnderApparitionRenderer extends GeoEntityRenderer<EnderApparitionEntity> {
	public EnderApparitionRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(ResourceLocation.fromNamespaceAndPath(
			Overcharged.MOD_ID,
			"ender_apparition"
		)));
		shadowRadius = 0.6F;
	}

	@Override
	protected void applyRotations(
		EnderApparitionEntity apparition,
		PoseStack poseStack,
		float ageInTicks,
		float rotationYaw,
		float partialTick,
		float scale
	) {
		super.applyRotations(apparition, poseStack, ageInTicks, rotationYaw, partialTick, scale);
		poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
	}

	@Override
	protected float getDeathMaxRotation(EnderApparitionEntity apparition) {
		return 0.0F;
	}
}
