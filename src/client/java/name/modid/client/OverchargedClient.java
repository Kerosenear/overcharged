package name.modid.client;

import name.modid.Overcharged;
import name.modid.FoodSpecialEffects;
import name.modid.FireflyEnchantment;
import name.modid.BucklerWindSoundPayload;
import name.modid.CopycatMarkerPayload;
import name.modid.CopycatMarkers;
import name.modid.EnderChestAvailabilityPayload;
import name.modid.EnderChestCooldownPayload;
import name.modid.HealthDebugPayload;
import name.modid.RecipeGatewayPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.thinkingstudio.ryoamiclights.api.DynamicLightHandler;
import org.thinkingstudio.ryoamiclights.api.DynamicLightHandlers;

public class OverchargedClient implements ClientModInitializer {
	private static final name.modid.NetherChestBlockEntity NETHER_CHEST_ITEM_RENDER_ENTITY =
		new name.modid.NetherChestBlockEntity(
			net.minecraft.core.BlockPos.ZERO,
			Overcharged.NETHER_CHEST.defaultBlockState().setValue(
				net.minecraft.world.level.block.ChestBlock.FACING,
				net.minecraft.core.Direction.SOUTH
			)
		);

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
		ClientPlayNetworking.registerGlobalReceiver(EnderChestCooldownPayload.TYPE, (payload, context) ->
			context.client().execute(() -> EnderChestClientState.startCooldown(payload.ticks()))
		);
		ClientPlayNetworking.registerGlobalReceiver(HealthDebugPayload.TYPE, (payload, context) ->
			context.client().execute(() -> HealthDebugClientState.setEnabled(payload.enabled()))
		);
		ClientPlayNetworking.registerGlobalReceiver(RecipeGatewayPayload.TYPE, (payload, context) ->
			context.client().execute(() -> RecipeGatewayClientState.update(payload.recipeIds()))
		);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> RecipeGatewayClientState.clear());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!HealthDebugClientState.isEnabled()
				|| client.player == null
				|| !(client.hitResult instanceof EntityHitResult hitResult)
				|| !(hitResult.getEntity() instanceof LivingEntity target)) {
				return;
			}
			client.player.displayClientMessage(
				Component.literal(String.format(java.util.Locale.ROOT, "HP: %.1f / %.1f", target.getHealth(), target.getMaxHealth())),
				true
			);
		});
		ClientPlayNetworking.registerGlobalReceiver(CopycatMarkerPayload.TYPE, (payload, context) ->
			context.client().execute(() -> CopycatMarkers.applyClientUpdate(payload))
		);
		BlockRenderLayerMap.INSTANCE.putBlock(Overcharged.ROSE_OF_LAPIS, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(Overcharged.LAPIS_MARK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(Overcharged.BASIC_BREWING_STAND, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(Overcharged.ENDER_SEAL_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(Overcharged.POTION_TRAP_BLOCK, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(Overcharged.POWDER_EXTRACTOR, RenderType.translucent());
		MenuScreens.register(Overcharged.POWDER_EXTRACTOR_MENU, PowderExtractorScreen::new);
		MenuScreens.register(Overcharged.QUIVER_MENU, QuiverScreen::new);
		MenuScreens.register(Overcharged.WEAPON_ARROW_SELECTOR_MENU, WeaponArrowSelectorScreen::new);
		BlockEntityRendererRegistry.register(Overcharged.COPYCAT_DUST_BLOCK_ENTITY, CopycatDustBlockEntityRenderer::new);
		BlockEntityRendererRegistry.register(Overcharged.NETHER_CHEST_BLOCK_ENTITY, NetherChestBlockEntityRenderer::new);
		BuiltinItemRendererRegistry.INSTANCE.register(Overcharged.NETHER_CHEST_ITEM, (stack, mode, matrices, vertices, light, overlay) ->
			Minecraft.getInstance().getBlockEntityRenderDispatcher().renderItem(
				NETHER_CHEST_ITEM_RENDER_ENTITY, matrices, vertices, light, overlay
			)
		);
		EntityRendererRegistry.register(Overcharged.ENDER_APPARITION, EnderApparitionRenderer::new);
		EntityRendererRegistry.register(Overcharged.DRIPSTONE_LURKER, DripstoneLurkerRenderer::new);
		EntityRendererRegistry.register(Overcharged.OVERCHARGED_GOLEM, OverchargedGolemRenderer::new);
		EntityRendererRegistry.register(Overcharged.ETHEREAL_ARCHER, EtherealArcherRenderer::new);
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
		ColorProviderRegistry.BLOCK.register(
			(state, world, position, tintIndex) -> tintIndex == 0 && world != null && position != null
				&& world.getBlockEntity(position) instanceof name.modid.PotionTrapBlockEntity trap
				&& trap.isArmed()
				? trap.getPotionColor()
				: 0xFFFFFF,
			Overcharged.POTION_TRAP_BLOCK
		);
		ColorProviderRegistry.ITEM.register(
			(stack, tintIndex) -> tintIndex == 1 ? getPotionTrapColor(stack) : 0xFFFFFF,
			Overcharged.POTION_TRAP
		);
		ColorProviderRegistry.ITEM.register(
			(stack, tintIndex) -> tintIndex == 0 ? 0xFF000000 | getPotionColor(stack) : -1,
			Overcharged.POTION_VIAL,
			Overcharged.SWIFTNESS_POTION_VIAL,
			Overcharged.REFILLABLE_REGENERATION_POTION
		);
		ColorProviderRegistry.ITEM.register(
			(stack, tintIndex) -> tintIndex == 0 ? getPotionColor(stack) : 0xFFFFFF,
			Overcharged.TIPPED_SIMPLE_ARROW
		);
	}

	private static int getPotionTrapColor(net.minecraft.world.item.ItemStack stack) {
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		return contents == null ? 0xFFFFFF : contents.getColor();
	}

	private static int getPotionColor(net.minecraft.world.item.ItemStack stack) {
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		return contents == null ? 0xFFFFFF : contents.getColor();
	}

	private static void registerGreatBowProperties() {
		registerGreatBowProperties(Overcharged.GREAT_BOW);
		registerGreatBowProperties(Overcharged.ELDER_GREAT_BOW);
	}

	private static void registerGreatBowProperties(net.minecraft.world.item.Item bow) {
		ItemProperties.register(
			bow,
			ResourceLocation.withDefaultNamespace("pulling"),
			(stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F
		);
		ItemProperties.register(
			bow,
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
					|| player.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET)
					|| FireflyEnchantment.isActive(player) ? 10 : 0,
				player -> false
			)
		);
		DynamicLightHandlers.registerDynamicLightHandler(
			Overcharged.ENDER_APPARITION,
			DynamicLightHandler.makeHandler(apparition -> 8, apparition -> false)
		);
	}
}
