package name.modid.mixin;

import name.modid.VanillaPortalTeleports;
import net.minecraft.world.entity.item.PrimedTnt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PrimedTnt.class)
public class PrimedTntMixin {
	@Inject(method = "explode", at = @At("HEAD"))
	private void markTntExplosionStart(CallbackInfo callbackInfo) {
		VanillaPortalTeleports.beginTntExplosion();
	}

	@Inject(method = "explode", at = @At("RETURN"))
	private void markTntExplosionEnd(CallbackInfo callbackInfo) {
		VanillaPortalTeleports.endTntExplosion();
	}
}
