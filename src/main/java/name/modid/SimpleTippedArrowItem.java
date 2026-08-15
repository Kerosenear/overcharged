package name.modid;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TippedArrowItem;
import net.minecraft.world.level.Level;

public class SimpleTippedArrowItem extends TippedArrowItem {
	public SimpleTippedArrowItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public AbstractArrow createArrow(Level level, ItemStack projectileStack, LivingEntity shooter, ItemStack weaponStack) {
		AbstractArrow arrow = super.createArrow(level, projectileStack, shooter, weaponStack);
		arrow.setBaseDamage(arrow.getBaseDamage() * 0.5D);
		return arrow;
	}
}
