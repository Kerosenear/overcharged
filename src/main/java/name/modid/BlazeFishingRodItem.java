package name.modid;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A fishing rod whose bobber can hook wakes on lava, but not on water. */
public final class BlazeFishingRodItem extends FishingRodItem {
	public BlazeFishingRodItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
		if (level instanceof ServerLevel && player.fishing != null) {
			((FishingHookState) player.fishing).overcharged$setLavaCapable(true);
		}
		return result;
	}
}
