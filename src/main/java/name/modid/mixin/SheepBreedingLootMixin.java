package name.modid.mixin;

import name.modid.BredMob;
import net.minecraft.world.entity.animal.Sheep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Sheep.class)
public class SheepBreedingLootMixin {
	@ModifyArg(
		method = "shear",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/entity/animal/Sheep;spawnAtLocation(Lnet/minecraft/world/level/ItemLike;I)Lnet/minecraft/world/entity/item/ItemEntity;"
		),
		index = 1
	)
	private int doubleWoolFromBredSheep(int count) {
		return ((BredMob) this).overcharged$isBred() ? count * 2 : count;
	}
}
