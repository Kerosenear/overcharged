package name.modid.mixin;

import name.modid.VanillaPortalTeleports;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NetherPortalBlock.class)
public class NetherPortalTeleportMixin {
	@Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
	private void redirectVanillaPortal(
		ServerLevel level,
		Entity entity,
		BlockPos position,
		CallbackInfoReturnable<DimensionTransition> callbackInfo
	) {
		callbackInfo.setReturnValue(VanillaPortalTeleports.getDestination(level, entity, position));
	}
}
