package name.modid.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.class)
public class EnderManCaveSpawnMixin {
	private static final int CAVE_ENDERMAN_SPAWN_CHANCE = 20;

	@Inject(method = "isValidEmptySpawnBlock", at = @At("HEAD"), cancellable = true)
	private static void makeEndermenRareUnderground(
		BlockGetter level,
		BlockPos position,
		BlockState state,
		FluidState fluidState,
		EntityType<?> entityType,
		CallbackInfoReturnable<Boolean> callbackInfo
	) {
		if (entityType == EntityType.ENDERMAN
			&& level instanceof ServerLevel serverLevel
			&& !serverLevel.canSeeSky(position)
			&& serverLevel.random.nextInt(CAVE_ENDERMAN_SPAWN_CHANCE) != 0) {
			callbackInfo.setReturnValue(false);
		}
	}
}
