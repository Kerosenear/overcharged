package name.modid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Snowball.class)
public class CobwebSnowballMixin {
	@Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
	private void placeCobwebOnImpact(HitResult hitResult, CallbackInfo callbackInfo) {
		Snowball snowball = (Snowball) (Object) this;
		if (!snowball.getItem().is(Items.COBWEB)) {
			return;
		}

		Level level = snowball.level();
		if (!level.isClientSide) {
			BlockPos placement = BlockPos.containing(hitResult.getLocation());
			if (!level.getBlockState(placement).canBeReplaced() && hitResult instanceof BlockHitResult blockHit) {
				placement = blockHit.getBlockPos().relative(blockHit.getDirection());
			}
			if (level.getBlockState(placement).canBeReplaced() && snowball.mayInteract(level, placement)) {
				level.setBlock(placement, Blocks.COBWEB.defaultBlockState(), 3);
			}
			snowball.discard();
		}
		callbackInfo.cancel();
	}
}
