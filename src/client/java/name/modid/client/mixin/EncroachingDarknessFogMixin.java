package name.modid.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import name.modid.Overcharged;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public class EncroachingDarknessFogMixin {
	@Shadow private static float fogRed;
	@Shadow private static float fogGreen;
	@Shadow private static float fogBlue;

	@Inject(method = "setupColor", at = @At("TAIL"))
	private static void neutralizeSoulSandValleyFog(
		Camera camera,
		float partialTick,
		ClientLevel level,
		int renderDistance,
		float darkenWorldAmount,
		CallbackInfo callbackInfo
	) {
        if (level.dimension() == Level.NETHER) {
			fogRed = 0.20F;
			fogGreen = 0.03F;
			fogBlue = 0.03F;
			RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0.0F);
		}
	}

	@Inject(method = "setupFog", at = @At("TAIL"))
	private static void applyEncroachingDarknessFog(
		Camera camera,
		FogRenderer.FogMode fogMode,
		float viewDistance,
		boolean thickFog,
		float partialTick,
		CallbackInfo callbackInfo
	) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}

		if (minecraft.player.hasEffect(Overcharged.ENCROACHING_DARKNESS_EFFECT)) {
			RenderSystem.setShaderFogStart(0.0F);
			RenderSystem.setShaderFogEnd(5.0F);
			return;
		}

		if (minecraft.player.level().dimension() == Level.NETHER && fogMode == FogRenderer.FogMode.FOG_TERRAIN) {
			RenderSystem.setShaderFogStart(viewDistance * 0.65F);
			RenderSystem.setShaderFogEnd(viewDistance);
		}
	}
}
