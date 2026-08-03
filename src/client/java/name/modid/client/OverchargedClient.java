package name.modid.client;

import name.modid.Overcharged;
import name.modid.FoodSpecialEffects;
import name.modid.BucklerWindSoundPayload;
import name.modid.EnderChestAvailabilityPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import org.thinkingstudio.ryoamiclights.api.DynamicLightHandler;
import org.thinkingstudio.ryoamiclights.api.DynamicLightHandlers;

public class OverchargedClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		registerGreatBowProperties();
		registerRyoamicLightsIntegration();
		ClientPlayNetworking.registerGlobalReceiver(BucklerWindSoundPayload.TYPE, (payload, context) ->
			context.client().execute(() -> Minecraft.getInstance().getSoundManager().play(
				SimpleSoundInstance.forUI(SoundEvents.BREEZE_WHIRL, 1.2F, 2.5F)
			))
		);
		ClientPlayNetworking.registerGlobalReceiver(EnderChestAvailabilityPayload.TYPE, (payload, context) ->
			context.client().execute(() -> EnderChestClientState.setAvailable(payload.available()))
		);
		BlockRenderLayerMap.INSTANCE.putBlock(Overcharged.ROSE_OF_LAPIS, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(Overcharged.LAPIS_MARK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(Overcharged.BASIC_BREWING_STAND, RenderType.cutout());
		BlockEntityRendererRegistry.register(Overcharged.COPYCAT_DUST_BLOCK_ENTITY, CopycatDustBlockEntityRenderer::new);
		BlockRenderLayerMap.INSTANCE.putFluids(
			RenderType.translucent(),
			Overcharged.INFUSED_WATER,
			Overcharged.FLOWING_INFUSED_WATER,
			Overcharged.SLUDGE,
			Overcharged.FLOWING_SLUDGE
		);
		registerInfusedWaterRendering();
		registerSludgeRendering();
		ParticleFactoryRegistry.getInstance().register(Overcharged.INFUSED_WATER_SPARKLE, InfusedWaterSparkleParticle.Provider::new);
		ParticleFactoryRegistry.getInstance().register(Overcharged.INFUSED_BEDROCK_DRIP_HANG, sprites -> new InfusedBedrockDripParticle.Provider(sprites, InfusedBedrockDripParticle.Stage.HANG));
		ParticleFactoryRegistry.getInstance().register(Overcharged.INFUSED_BEDROCK_DRIP_FALL, sprites -> new InfusedBedrockDripParticle.Provider(sprites, InfusedBedrockDripParticle.Stage.FALL));
		ParticleFactoryRegistry.getInstance().register(Overcharged.INFUSED_BEDROCK_DRIP_LAND, sprites -> new InfusedBedrockDripParticle.Provider(sprites, InfusedBedrockDripParticle.Stage.LAND));
		ColorProviderRegistry.BLOCK.register(
			(state, world, position, tintIndex) -> tintIndex == 0 ? 0xFF3030 : 0xFFFFFF,
			Overcharged.BASIC_BREWING_STAND
		);
		ColorProviderRegistry.BLOCK.register(
			(state, world, position, tintIndex) -> tintIndex == 0 ? 0xFF8FC4 : 0xFFFFFF,
			Overcharged.INFUSED_WATER_CAULDRON
		);
		ColorProviderRegistry.BLOCK.register(
			(state, world, position, tintIndex) -> tintIndex == 0 ? 0x6D706D : 0xFFFFFF,
			Overcharged.SLUDGE_CAULDRON
		);
	}

	private static void registerGreatBowProperties() {
		ItemProperties.register(
			Overcharged.GREAT_BOW,
			ResourceLocation.withDefaultNamespace("pulling"),
			(stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F
		);
		ItemProperties.register(
			Overcharged.GREAT_BOW,
			ResourceLocation.withDefaultNamespace("pull"),
			(stack, level, entity, seed) -> entity == null || !entity.isUsingItem() || entity.getUseItem() != stack
				? 0.0F
				: (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks()) / 40.0F
		);
	}

	private static void registerInfusedWaterRendering() {
		registerWaterFluidRendering(Overcharged.INFUSED_WATER, Overcharged.FLOWING_INFUSED_WATER, 0xFFFF8FC4);
	}

	private static void registerSludgeRendering() {
		registerWaterFluidRendering(Overcharged.SLUDGE, Overcharged.FLOWING_SLUDGE, 0xFF6D706D);
	}

	private static void registerWaterFluidRendering(
		net.minecraft.world.level.material.Fluid still,
		net.minecraft.world.level.material.Fluid flowing,
		int color
	) {
		FluidRenderHandler waterHandler = FluidRenderHandlerRegistry.INSTANCE.get(net.minecraft.world.level.material.Fluids.WATER);
		FluidRenderHandlerRegistry.INSTANCE.register(
			still,
			flowing,
			new FluidRenderHandler() {
				@Override
				public net.minecraft.client.renderer.texture.TextureAtlasSprite[] getFluidSprites(
					net.minecraft.world.level.BlockAndTintGetter view,
					net.minecraft.core.BlockPos position,
					net.minecraft.world.level.material.FluidState state
				) {
					return waterHandler.getFluidSprites(view, position, state);
				}

				@Override
				public int getFluidColor(
					net.minecraft.world.level.BlockAndTintGetter view,
					net.minecraft.core.BlockPos position,
					net.minecraft.world.level.material.FluidState state
				) {
					return color;
				}
			}
		);
	}

	private static void registerRyoamicLightsIntegration() {
		if (!FabricLoader.getInstance().isModLoaded("ryoamiclights")) {
			return;
		}
		DynamicLightHandlers.registerDynamicLightHandler(
			EntityType.PLAYER,
			DynamicLightHandler.makeHandler(
				player -> FoodSpecialEffects.playerEmitsLight(player)
					|| player.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET) ? 10 : 0,
				player -> false
			)
		);
	}
}
