package name.modid.mixin;

import name.modid.AncientMud;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class AncientMudMovementMixin {
	@Inject(method="getFrictionInfluencedSpeed",at=@At("RETURN"),cancellable=true)
	private void ancientMudGroundSpeed(float friction,CallbackInfoReturnable<Float> callback) {
		if(AncientMud.touching((LivingEntity)(Object)this)) callback.setReturnValue(AncientMud.acceleration(callback.getReturnValue(),true));
	}
}
