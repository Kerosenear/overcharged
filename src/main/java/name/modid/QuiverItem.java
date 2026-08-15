package name.modid;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class QuiverItem extends Item {
	public QuiverItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack quiver = player.getItemInHand(hand);
		if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
			QuiverMenu.open(serverPlayer, hand, quiver);
		}
		return InteractionResultHolder.sidedSuccess(quiver, level.isClientSide);
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable("item.overcharged.quiver");
	}
}
