package name.modid.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(Minecraft.class)
public class MinecraftPickBlockMixin {
	@ModifyConstant(method = "pickBlock", constant = @Constant(intValue = 36))
	private int shiftCreativePickBlockHotbarStart(int original) {
		return 41;
	}
}
