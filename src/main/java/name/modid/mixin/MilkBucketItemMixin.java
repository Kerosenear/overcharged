package name.modid.mixin;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MilkBucketItem.class)
public class MilkBucketItemMixin {
	private static final int MILK_CHARGES = 6;

	@Inject(method = "finishUsingItem", at = @At("HEAD"), cancellable = true)
	private void drinkMilkCharge(
		ItemStack stack,
		Level level,
		LivingEntity consumer,
		CallbackInfoReturnable<ItemStack> callbackInfo
	) {
		if (consumer instanceof ServerPlayer serverPlayer) {
			CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
			serverPlayer.awardStat(Stats.ITEM_USED.get(Items.MILK_BUCKET));
		}
		if (!level.isClientSide) {
			consumer.removeAllEffects();
		}

		if (consumer instanceof Player player && !player.getAbilities().instabuild && !level.isClientSide) {
			int usedCharges = stack.getOrDefault(DataComponents.DAMAGE, 0);
			if (usedCharges >= MILK_CHARGES - 1) {
				callbackInfo.setReturnValue(new ItemStack(Items.BUCKET));
				return;
			}
			stack.set(DataComponents.MAX_DAMAGE, MILK_CHARGES);
			stack.set(DataComponents.DAMAGE, usedCharges + 1);
		}

		callbackInfo.setReturnValue(stack);
	}

	@Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
	private void makeMilkFast(ItemStack stack, LivingEntity user, CallbackInfoReturnable<Integer> callbackInfo) {
		callbackInfo.setReturnValue(8);
	}
}
