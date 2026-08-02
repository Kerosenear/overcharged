package name.modid.mixin;

import name.modid.SwampBarrier;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public class SwampBarrierMovementMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
	private void preventEnteringProtectedSwamp(ServerboundMovePlayerPacket packet, CallbackInfo callbackInfo) {
		double x = packet.getX(player.getX());
		double y = packet.getY(player.getY());
		double z = packet.getZ(player.getZ());
		if (!SwampBarrier.blocksMovement(player, x, y, z)) {
			return;
		}

		SwampBarrier.notifyTouched(player);
		((ServerGamePacketListenerImpl) (Object) this).teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
		callbackInfo.cancel();
	}
}
