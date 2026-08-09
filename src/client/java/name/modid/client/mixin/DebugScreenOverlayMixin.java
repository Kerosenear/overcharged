package name.modid.client.mixin;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DebugScreenOverlay.class)
public class DebugScreenOverlayMixin {
	@Inject(method = "getGameInformation", at = @At("RETURN"))
	private void hideCoordinatesWithoutCheats(CallbackInfoReturnable<List<String>> callbackInfo) {
		IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
		if (server == null || server.getWorldData().isAllowCommands()) {
			return;
		}

		callbackInfo.getReturnValue().removeIf(line ->
			line.startsWith("XYZ:")
				|| line.startsWith("Block:")
				|| line.startsWith("Chunk:")
				|| line.contains("Targeted Block:")
				|| line.contains("Targeted Fluid:")
		);
	}
}
