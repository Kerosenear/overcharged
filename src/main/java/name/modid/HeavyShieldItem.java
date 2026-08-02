package name.modid;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;

public class HeavyShieldItem extends ShieldItem {
	public HeavyShieldItem(Properties properties) {
		super(properties);
	}

	@Override
	public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
		super.releaseUsing(stack, level, entity, timeLeft);
		if (!level.isClientSide && entity instanceof Player player) {
			player.getCooldowns().addCooldown(this, 40);
		}
	}
}
