package name.modid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import name.modid.DripstoneLurkerEntity;
import name.modid.Overcharged;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class DripstoneLurkerRenderer extends GeoEntityRenderer<DripstoneLurkerEntity> {
	public DripstoneLurkerRenderer(EntityRendererProvider.Context context) {
		super(context, new DefaultedEntityGeoModel<>(ResourceLocation.fromNamespaceAndPath(
			Overcharged.MOD_ID,
			"dripstone_lurker"
		)));
		shadowRadius = 0.65F;
	}

	@Override
	protected float getDeathMaxRotation(DripstoneLurkerEntity lurker) {
		return 0.0F;
	}

	@Override
	protected void applyRotations(
		DripstoneLurkerEntity lurker,
		PoseStack poseStack,
		float ageInTicks,
		float rotationYaw,
		float partialTick,
		float scale
	) {
		super.applyRotations(lurker, poseStack, ageInTicks, rotationYaw, partialTick, scale);
		poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
	}
}
