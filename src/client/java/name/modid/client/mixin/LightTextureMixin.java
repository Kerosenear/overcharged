package name.modid.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import name.modid.client.clouds.OverchargedClouds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightTexture.class)
public class LightTextureMixin {
	private static final float NIGHT_NATURAL_LIGHT_MULTIPLIER = 0.15F;

	@Shadow @Final
	private NativeImage lightPixels;

	@Inject(
		method = "updateLightTexture",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/texture/DynamicTexture;upload()V"
		)
	)
	private void shadeOverworldNaturalLight(float partialTick, CallbackInfo callbackInfo) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (level == null || !level.dimension().equals(Level.OVERWORLD)) {
			return;
		}

		float nightProgress = 1.0F - level.getSkyDarken(partialTick);
		// Vanilla sky brightness bottoms out at .2 at night; preserve the existing night treatment exactly.
		float daylight = Math.clamp((0.8F - nightProgress) / 0.8F, 0.0F, 1.0F);
		float cloudDarkening = (1.0F - OverchargedClouds.skyLightMultiplier()) * daylight;
		if (nightProgress <= 0.0F && cloudDarkening <= 0.0F) {
			return;
		}

		float naturalDarkening = 1.0F - (1.0F - nightProgress * (1.0F - NIGHT_NATURAL_LIGHT_MULTIPLIER))
			* (1.0F - cloudDarkening);
		for (int skyLight = 0; skyLight < 16; skyLight++) {
			float skyLightStrength = skyLight / 15.0F;
			for (int blockLight = 0; blockLight < 16; blockLight++) {
				float blockLightStrength = blockLight / 15.0F;
				float factor = 1.0F - naturalDarkening * skyLightStrength * (1.0F - blockLightStrength);
				int color = lightPixels.getPixelRGBA(blockLight, skyLight);
				lightPixels.setPixelRGBA(blockLight, skyLight, darken(color, factor));
			}
		}
	}

	private static int darken(int color, float factor) {
		int red = (int) ((color & 0xFF) * factor);
		int green = (int) ((color >>> 8 & 0xFF) * factor);
		int blue = (int) ((color >>> 16 & 0xFF) * factor);
		return color & 0xFF000000 | blue << 16 | green << 8 | red;
	}
}
