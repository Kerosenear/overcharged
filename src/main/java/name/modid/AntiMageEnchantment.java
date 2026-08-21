package name.modid;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Detects the Anti Mage enchantment on either hand-held buckler. */
public final class AntiMageEnchantment {
	public static final ResourceKey<Enchantment> KEY = ResourceKey.create(
		Registries.ENCHANTMENT,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "anti_mage")
	);

	private AntiMageEnchantment() {
	}

	public static boolean isActive(Player player) {
		Holder<Enchantment> enchantment = player.registryAccess()
			.registryOrThrow(Registries.ENCHANTMENT)
			.getHolder(KEY)
			.orElse(null);
		return enchantment != null && (isEnchantedBuckler(player.getMainHandItem(), enchantment)
			|| isEnchantedBuckler(player.getOffhandItem(), enchantment));
	}

	private static boolean isEnchantedBuckler(ItemStack stack, Holder<Enchantment> enchantment) {
		if (!stack.is(Overcharged.BUCKLER)) {
			return false;
		}
		ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		return enchantments.getLevel(enchantment) > 0;
	}
}
