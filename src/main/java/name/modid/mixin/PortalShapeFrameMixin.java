package name.modid.mixin;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.PortalShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PortalShape.class)
public class PortalShapeFrameMixin {
	@Shadow @Final @Mutable private static BlockBehaviour.StatePredicate FRAME;

	@Inject(method = "<clinit>", at = @At("TAIL"))
	private static void acceptTeleportFrameMaterials(CallbackInfo callbackInfo) {
		FRAME = (state, level, position) -> state.is(Blocks.OBSIDIAN)
			|| state.is(Blocks.GLOWSTONE)
			|| state.is(Blocks.REDSTONE_BLOCK)
			|| state.is(Blocks.LAPIS_BLOCK);
	}
}
