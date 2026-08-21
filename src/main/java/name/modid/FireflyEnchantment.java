package name.modid;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class FireflyEnchantment {
	public static final ResourceKey<Enchantment> KEY = ResourceKey.create(
		Registries.ENCHANTMENT,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "firefly")
	);

	private FireflyEnchantment() {
	}

	public static boolean isActive(LivingEntity entity) {
		Holder<Enchantment> enchantment = entity.registryAccess()
			.registryOrThrow(Registries.ENCHANTMENT)
			.getHolder(KEY)
			.orElse(null);
		if (enchantment == null) {
			return false;
		}
		ItemStack helmet = entity.getItemBySlot(EquipmentSlot.HEAD);
		ItemEnchantments enchantments = helmet.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		return enchantments.getLevel(enchantment) > 0;
	}

	public static ItemStack createBook(Holder<Enchantment> enchantment) {
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		enchantments.set(enchantment, 1);
		book.set(DataComponents.STORED_ENCHANTMENTS, enchantments.toImmutable());
		return book;
	}
}
