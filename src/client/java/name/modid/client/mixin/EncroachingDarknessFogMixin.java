package name.modid.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import name.modid.Overcharged;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public class EncroachingDarknessFogMixin {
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
		if (minecraft.player == null || !minecraft.player.hasEffect(Overcharged.ENCROACHING_DARKNESS_EFFECT)) {
			return;
		}

		RenderSystem.setShaderFogStart(0.0F);
		RenderSystem.setShaderFogEnd(5.0F);
	}
}
