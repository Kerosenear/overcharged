package name.modid;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** A low-health damage bonus for weapons and tools. */
public final class AdrenalineEnchantment {
	public static final ResourceKey<Enchantment> KEY = ResourceKey.create(
		Registries.ENCHANTMENT,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "adrenaline")
	);
	private static final float HEALTH_THRESHOLD = 16.0F;

	private AdrenalineEnchantment() {
	}

	public static float damageBonus(Player player) {
		return damageBonus(player, player.getMainHandItem());
	}

	public static float damageBonus(Player player, ItemStack weapon) {
		if (player.getHealth() >= HEALTH_THRESHOLD) {
			return 0.0F;
		}
		Holder<Enchantment> enchantment = player.registryAccess()
			.registryOrThrow(Registries.ENCHANTMENT)
			.getHolder(KEY)
			.orElse(null);
		if (enchantment == null) {
			return 0.0F;
		}
		ItemEnchantments enchantments = weapon.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		return enchantments.getLevel(enchantment) > 0 ? 1.0F : 0.0F;
	}

	public static ItemStack createBook(Holder<Enchantment> enchantment) {
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		enchantments.set(enchantment, 1);
		book.set(DataComponents.STORED_ENCHANTMENTS, enchantments.toImmutable());
		return book;
	}
}
