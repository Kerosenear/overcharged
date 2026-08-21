package name.modid.mixin;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
public class CobwebItemMixin {
	private static final int MAX_THROW_DRAW_TICKS = 20;

	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void startChargingCobweb(
		Level level,
		Player player,
		InteractionHand hand,
		CallbackInfoReturnable<InteractionResultHolder<ItemStack>> callbackInfo
	) {
		ItemStack stack = player.getItemInHand(hand);
		if ((!stack.is(Items.COBWEB) && !stack.is(Items.TNT)) || player.isShiftKeyDown()) {
			return;
		}
		player.startUsingItem(hand);
		callbackInfo.setReturnValue(InteractionResultHolder.consume(stack));
	}

	@Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
	private void getCobwebUseDuration(ItemStack stack, LivingEntity user, CallbackInfoReturnable<Integer> callbackInfo) {
		if (stack.is(Items.COBWEB) || stack.is(Items.TNT)) {
			callbackInfo.setReturnValue(72_000);
		}
	}

	@Inject(method = "getUseAnimation", at = @At("HEAD"), cancellable = true)
	private void getCobwebUseAnimation(ItemStack stack, CallbackInfoReturnable<UseAnim> callbackInfo) {
		if (stack.is(Items.COBWEB) || stack.is(Items.TNT)) {
			callbackInfo.setReturnValue(UseAnim.BOW);
		}
	}

	@Inject(method = "releaseUsing", at = @At("HEAD"))
	private void throwCobweb(ItemStack stack, Level level, LivingEntity user, int timeLeft, CallbackInfo callbackInfo) {
		if ((!stack.is(Items.COBWEB) && !stack.is(Items.TNT)) || level.isClientSide) {
			return;
		}
		int drawTicks = 72_000 - timeLeft;
		float charge = Math.min(1.0F, drawTicks / (float)MAX_THROW_DRAW_TICKS);
		if (charge < 0.1F) {
			return;
		}

		if (stack.is(Items.COBWEB)) {
			Snowball webProjectile = new Snowball(level, user);
			webProjectile.setItem(new ItemStack(Items.COBWEB));
			webProjectile.shootFromRotation(user, user.getXRot(), user.getYRot(), 0.0F, charge * 3.0F, 1.0F);
			level.addFreshEntity(webProjectile);
			level.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.ARROW_SHOOT, user.getSoundSource(), 1.0F, 1.0F);
		} else {
			PrimedTnt tnt = new PrimedTnt(level, user.getX(), user.getEyeY() - 0.2D, user.getZ(), user);
			// A deliberately short throw: full charge reaches roughly ten blocks before the fuse ends.
			tnt.setDeltaMovement(user.getLookAngle().normalize().scale(0.55D * charge).add(user.getDeltaMovement()));
			level.addFreshEntity(tnt);
			level.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.TNT_PRIMED, user.getSoundSource(), 1.0F, 1.0F);
		}
		if (!(user instanceof Player player) || !player.getAbilities().instabuild) {
			stack.consume(1, user);
		}
	}
}
