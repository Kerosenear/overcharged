package name.modid.client.mixin;

import com.mojang.blaze3d.platform.NativeImage;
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
	private void darkenOverworldNights(float partialTick, CallbackInfo callbackInfo) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (level == null || !level.dimension().equals(Level.OVERWORLD)) {
			return;
		}

		float nightProgress = 1.0F - level.getSkyDarken(partialTick);
		if (nightProgress <= 0.0F) {
			return;
		}

		for (int skyLight = 0; skyLight < 16; skyLight++) {
			float skyLightStrength = skyLight / 15.0F;
			for (int blockLight = 0; blockLight < 16; blockLight++) {
				float blockLightStrength = blockLight / 15.0F;
				float factor = 1.0F - nightProgress * skyLightStrength
					* (1.0F - blockLightStrength) * (1.0F - NIGHT_NATURAL_LIGHT_MULTIPLIER);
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
