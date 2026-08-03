package name.modid;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class GreatBowItem extends BowItem {
	private static final int COOLDOWN_TICKS = 200;

	public GreatBowItem(Properties properties) {
		super(properties);
	}

	@Override
	public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
		int drawTime = getUseDuration(stack, entity) - timeLeft;
		boolean canFire = entity instanceof Player player && !player.getProjectile(stack).isEmpty() && drawTime >= 5;
		super.releaseUsing(stack, level, entity, timeLeft);
		if (canFire && entity instanceof Player player) {
			player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
		}
	}

	@Override
	protected void shootProjectile(
		LivingEntity shooter,
		Projectile projectile,
		int projectileIndex,
		float velocity,
		float inaccuracy,
		float angle,
		LivingEntity target
	) {
		super.shootProjectile(shooter, projectile, projectileIndex, velocity * 1.25F, inaccuracy * 0.1F, angle, target);
	}
}
