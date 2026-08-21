package name.modid.mixin;

import name.modid.PlayerArrowHolder;
import name.modid.WaterRangerEnchantment;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
public class PlayerArrowMixin implements PlayerArrowHolder {
	@Unique
	private static final String OVERCHARGED_BOW_ADJUSTED = "OverchargedBowAdjusted";
	@Unique
	private static final String OVERCHARGED_GREAT_BOW_ARROW = "OverchargedGreatBowArrow";
	@Unique
	private boolean overcharged$bowAdjusted;
	@Unique
	private boolean overcharged$greatBowArrow;

	@Override
	public boolean overcharged$isBowAdjusted() {
		return overcharged$bowAdjusted;
	}

	@Override
	public void overcharged$setBowAdjusted(boolean adjusted) {
		overcharged$bowAdjusted = adjusted;
	}

	@Override
	public boolean overcharged$isGreatBowArrow() {
		return overcharged$greatBowArrow;
	}

	@Override
	public void overcharged$setGreatBowArrow(boolean greatBowArrow) {
		overcharged$greatBowArrow = greatBowArrow;
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void saveBowAdjustment(CompoundTag tag, CallbackInfo callbackInfo) {
		tag.putBoolean(OVERCHARGED_BOW_ADJUSTED, overcharged$bowAdjusted);
		tag.putBoolean(OVERCHARGED_GREAT_BOW_ARROW, overcharged$greatBowArrow);
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void loadBowAdjustment(CompoundTag tag, CallbackInfo callbackInfo) {
		overcharged$bowAdjusted = tag.getBoolean(OVERCHARGED_BOW_ADJUSTED);
		overcharged$greatBowArrow = tag.getBoolean(OVERCHARGED_GREAT_BOW_ARROW);
	}

	@Inject(method = "doKnockback", at = @At("HEAD"), cancellable = true)
	private void preventBowKnockback(LivingEntity target, DamageSource damageSource, CallbackInfo callbackInfo) {
		if (overcharged$bowAdjusted) {
			callbackInfo.cancel();
		}
	}

	@Inject(method = "doKnockback", at = @At("TAIL"))
	private void launchGreatBowTargets(LivingEntity target, DamageSource damageSource, CallbackInfo callbackInfo) {
		if (!overcharged$greatBowArrow) {
			return;
		}
		AbstractArrow arrow = (AbstractArrow) (Object) this;
		double resistance = Math.max(0.0D, 1.0D - target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
		Vec3 direction = arrow.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D).normalize().scale(1.8D * resistance);
		if (direction.lengthSqr() > 0.0D) {
			target.push(direction.x, 0.3D, direction.z);
		}
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void accelerateWaterRangerArrow(CallbackInfo callbackInfo) {
		AbstractArrow arrow = (AbstractArrow) (Object) this;
		if (arrow.isInWater() && WaterRangerEnchantment.isApplied(arrow.level(), arrow.getWeaponItem())) {
			arrow.setDeltaMovement(arrow.getDeltaMovement().scale(1.8D));
		}
	}

}
