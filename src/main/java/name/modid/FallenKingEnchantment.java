package name.modid;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Damage granted by a Fallen King sword for every heart locked by cursed-heart mechanics. */
public final class FallenKingEnchantment {
	public static final ResourceKey<Enchantment> KEY = ResourceKey.create(
		Registries.ENCHANTMENT,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "fallen_king")
	);

	private FallenKingEnchantment() {
	}

	public static float damageBonus(Player player) {
		ItemStack weapon = player.getMainHandItem();
		return damageBonus(player, weapon);
	}

	public static float damageBonus(Player player, ItemStack weapon) {
		if (!(weapon.getItem() instanceof SwordItem)) {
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
		if (enchantments.getLevel(enchantment) <= 0) {
			return 0.0F;
		}
		// +0.5 damage per locked heart (two health points), including Desolation.
		return 0.25F * CursedHeartMechanics.lockedHealth(player);
	}

	public static ItemStack createBook(Holder<Enchantment> enchantment) {
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		enchantments.set(enchantment, 1);
		book.set(DataComponents.STORED_ENCHANTMENTS, enchantments.toImmutable());
		return book;
	}
}
