package name.modid.mixin;

import name.modid.HiveVisitTrackedBee;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BeehiveBlockEntity.class)
public class BeehiveBlockEntityMixin {
	@Inject(method = "addOccupant", at = @At("HEAD"))
	private void recordHiveVisit(Entity occupant, CallbackInfo callbackInfo) {
		if (occupant instanceof Bee) {
			((HiveVisitTrackedBee) occupant).overcharged$resetHiveVisitTimer();
		}
	}
}
