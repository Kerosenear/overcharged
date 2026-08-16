package name.modid.client;

import name.modid.Overcharged;
import name.modid.OverchargedGolemEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class OverchargedGolemRenderer extends GeoEntityRenderer<OverchargedGolemEntity> {
	private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"geo/entity/overcharged_golem.geo.json"
	);
	private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"animations/entity/overcharged_golem.animation.json"
	);
	private static final ResourceLocation[] TEXTURES = {
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "textures/entity/overcharged_golem.png"),
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "textures/entity/overcharged_golem_2.png"),
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "textures/entity/overcharged_golem_3.png"),
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "textures/entity/overcharged_golem_4.png")
	};

	public OverchargedGolemRenderer(EntityRendererProvider.Context context) {
		super(context, new GeoModel<>() {
			@Override
			public ResourceLocation getModelResource(OverchargedGolemEntity golem) {
				return MODEL;
			}

			@Override
			public ResourceLocation getTextureResource(OverchargedGolemEntity golem) {
				return TEXTURES[golem.getDamageStage()];
			}

			@Override
			public ResourceLocation getAnimationResource(OverchargedGolemEntity golem) {
				return ANIMATIONS;
			}
		});
		shadowRadius = 0.85F;
		addRenderLayer(new OverchargedGolemFlashLayer(this));
	}

	@Override
	protected float getDeathMaxRotation(OverchargedGolemEntity golem) {
		return 0.0F;
	}

}
