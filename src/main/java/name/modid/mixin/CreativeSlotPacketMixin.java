package name.modid.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ServerGamePacketListenerImpl.class)
public class CreativeSlotPacketMixin {
	@ModifyConstant(
		method = "handleSetCreativeModeSlot",
		constant = @Constant(intValue = 45),
		require = 1
	)
	private int allowExpandedInventoryMenuSlots(int original) {
		return 41;
	}

}
