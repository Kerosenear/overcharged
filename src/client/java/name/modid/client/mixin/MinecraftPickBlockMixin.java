package name.modid.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(Minecraft.class)
public class MinecraftPickBlockMixin {
	@ModifyConstant(method = "pickBlock", constant = @Constant(intValue = 36))
	private int shiftCreativePickBlockHotbarStart(int original) {
		// InventoryMenu's shortened layout puts the nine hotbar slots at 32..40.
		// Creative pick-block must send those actual menu slot IDs to the server.
		return 32;
	}
}
