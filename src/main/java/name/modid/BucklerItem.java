package name.modid;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;

public class BucklerItem extends ShieldItem {
	private static final int COOLDOWN_TICKS = 200;

	public BucklerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.OFF_HAND) {
			return super.use(level, player, hand);
		}
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this)) {
			return InteractionResultHolder.fail(stack);
		}
		if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
			BucklerAbility.activate(serverPlayer);
			stack.hurtAndBreak(Math.max(1, (int) Math.ceil(stack.getMaxDamage() * 0.10D)), player, EquipmentSlot.OFFHAND);
			player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}
}
