package name.modid.mixin;

import name.modid.KindnessPacifiedMob;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public class MobKindnessMixin implements KindnessPacifiedMob {
	@Unique
	private static final String OVERCHARGED_KINDNESS_TICKS = "OverchargedKindnessTicks";
	@Unique
	private int overcharged$kindnessTicks;
	@Unique
	private int overcharged$hurtTimestampAtKindness;

	@Override
	public void overcharged$pacifyFor(int ticks) {
		Mob mob = (Mob) (Object) this;
		overcharged$kindnessTicks = ticks;
		overcharged$hurtTimestampAtKindness = mob.getLastHurtByMobTimestamp();
		if (mob.getTarget() instanceof Player) {
			mob.setTarget(null);
		}
	}

	@Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
	private void blockPlayerAggroDuringKindness(LivingEntity target, CallbackInfo callbackInfo) {
		if (!(target instanceof Player) || overcharged$kindnessTicks <= 0) {
			return;
		}

		Mob mob = (Mob) (Object) this;
		if (mob.getLastHurtByMob() == target && mob.getLastHurtByMobTimestamp() > overcharged$hurtTimestampAtKindness) {
			overcharged$kindnessTicks = 0;
			return;
		}
		callbackInfo.cancel();
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void tickKindness(CallbackInfo callbackInfo) {
		if (overcharged$kindnessTicks <= 0) {
			return;
		}

		Mob mob = (Mob) (Object) this;
		if (mob.getLastHurtByMob() instanceof Player && mob.getLastHurtByMobTimestamp() > overcharged$hurtTimestampAtKindness) {
			overcharged$kindnessTicks = 0;
			return;
		}

		overcharged$kindnessTicks--;
		if (mob.getTarget() instanceof Player) {
			mob.setTarget(null);
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveKindness(CompoundTag tag, CallbackInfo callbackInfo) {
		if (overcharged$kindnessTicks > 0) {
			tag.putInt(OVERCHARGED_KINDNESS_TICKS, overcharged$kindnessTicks);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadKindness(CompoundTag tag, CallbackInfo callbackInfo) {
		overcharged$kindnessTicks = tag.getInt(OVERCHARGED_KINDNESS_TICKS);
		Mob mob = (Mob) (Object) this;
		overcharged$hurtTimestampAtKindness = mob.getLastHurtByMobTimestamp();
	}
}
