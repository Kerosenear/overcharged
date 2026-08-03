package name.modid.mixin;

import name.modid.GreatBowItem;
import name.modid.Overcharged;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BowItem.class)
public class BowItemMixin {
	@ModifyVariable(method = "releaseUsing", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int adjustBowDrawTime(int timeLeft) {
		int usedTicks = 72_000 - timeLeft;
		if ((Object) this instanceof GreatBowItem) {
			return 72_000 - usedTicks / 2;
		}
		if ((Object) this.getClass() == BowItem.class) {
			return Math.max(0, 72_000 - Math.round(usedTicks * 2.5F));
		}
		return timeLeft;
	}

	@Redirect(
		method = "releaseUsing",
		at = @At(value = "FIELD", target = "Lnet/minecraft/sounds/SoundEvents;ARROW_SHOOT:Lnet/minecraft/sounds/SoundEvent;")
	)
	private SoundEvent replaceGreatBowShotSound() {
		return (Object) this instanceof GreatBowItem ? Overcharged.GREAT_BOW_SHOOT : SoundEvents.ARROW_SHOOT;
	}
}
