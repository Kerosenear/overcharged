package name.modid.client;

import name.modid.EtherealArcherEntity;
import name.modid.Overcharged;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class EtherealArcherRenderer extends GeoEntityRenderer<EtherealArcherEntity> {
	private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID, "geo/entity/ethereal_archer.geo.json"
	);
	private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID, "animations/entity/ethereal_archer.animation.json"
	);
	private static final ResourceLocation NORMAL_TEXTURE = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID, "textures/entity/ethereal_archer.png"
	);
	private static final ResourceLocation DECAYED_TEXTURE = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID, "textures/entity/ethereal_archer_decayed.png"
	);

	public EtherealArcherRenderer(EntityRendererProvider.Context context) {
		super(context, new GeoModel<>() {
			@Override
			public ResourceLocation getModelResource(EtherealArcherEntity archer) {
				return MODEL;
			}

			@Override
			public ResourceLocation getTextureResource(EtherealArcherEntity archer) {
				return archer.level().dimension() == Level.NETHER ? NORMAL_TEXTURE : DECAYED_TEXTURE;
			}

			@Override
			public ResourceLocation getAnimationResource(EtherealArcherEntity archer) {
				return ANIMATIONS;
			}
		});
		shadowRadius = 0.7F;
	}

	@Override
	protected float getDeathMaxRotation(EtherealArcherEntity archer) {
		return 0.0F;
	}
}
