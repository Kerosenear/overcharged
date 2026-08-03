package name.modid.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public class SkeletonBowDropMixin {
	@Inject(method = "dropCustomDeathLoot", at = @At("HEAD"))
	private void removeSkeletonBowDrop(ServerLevel level, DamageSource damageSource, boolean causedByPlayer, CallbackInfo callbackInfo) {
		Mob mob = (Mob) (Object) this;
		if (mob instanceof AbstractSkeleton && mob.getMainHandItem().is(Items.BOW)) {
			mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		}
	}
}
