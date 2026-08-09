package name.modid;

import name.modid.mixin.EnchantmentMenuAccessor;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

public final class EnchantingTableActions {
	private EnchantingTableActions() {
	}

	public static void apply(ServerPlayer player, int containerId, ResourceLocation enchantmentId) {
		if (!(player.containerMenu instanceof EnchantmentMenu menu)
			|| menu.containerId != containerId
			|| !menu.stillValid(player)) {
			return;
		}

		Container enchantSlots = ((EnchantmentMenuAccessor) menu).overcharged$getEnchantSlots();
		ItemStack itemStack = enchantSlots.getItem(0);
		int enchantmentCount = EnchantingTableOptions.enchantmentCount(itemStack);
		if (EnchantingTableOptions.isAtEnchantmentLimit(itemStack)
			|| player.experienceLevel < EnchantingBalanceConfig.getRequiredLevel(itemStack, enchantmentCount)) {
			return;
		}
		Holder<Enchantment> enchantment = player.registryAccess()
			.registryOrThrow(Registries.ENCHANTMENT)
			.getHolder(ResourceKey.create(Registries.ENCHANTMENT, enchantmentId))
			.orElse(null);
		if (enchantment == null || !EnchantingTableOptions.forItem(player.registryAccess(), itemStack).contains(enchantment)) {
			return;
		}

		if (itemStack.is(Items.BOOK)) {
			itemStack = itemStack.transmuteCopy(Items.ENCHANTED_BOOK);
			enchantSlots.setItem(0, itemStack);
		}
		itemStack.enchant(enchantment, 1);
		enchantSlots.setChanged();
		player.awardStat(Stats.ENCHANT_ITEM);
		CriteriaTriggers.ENCHANTED_ITEM.trigger(player, itemStack, 0);
		((EnchantmentMenuAccessor) menu).overcharged$getAccess().execute((level, position) ->
			level.playSound(null, position, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F)
		);
		menu.broadcastChanges();
	}
}
