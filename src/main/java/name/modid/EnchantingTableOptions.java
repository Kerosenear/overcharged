package name.modid;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.core.component.DataComponents;

import java.util.Comparator;
import java.util.List;

public final class EnchantingTableOptions {
	private EnchantingTableOptions() {
	}

	public static List<Holder<Enchantment>> forItem(RegistryAccess registryAccess, ItemStack itemStack) {
		if (itemStack.isEmpty() || isAtEnchantmentLimit(itemStack)) {
			return List.of();
		}
		HolderSet.Named<Enchantment> availableEnchantments = registryAccess
			.registryOrThrow(Registries.ENCHANTMENT)
			.getTag(EnchantmentTags.IN_ENCHANTING_TABLE)
			.orElse(null);
		if (availableEnchantments == null) {
			return List.of();
		}

		ItemEnchantments currentEnchantments = itemStack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		return availableEnchantments.stream()
			.filter(enchantment -> !DisabledTools.isFishingEnchantment(enchantment))
			.filter(enchantment -> itemStack.is(Items.BOOK) || enchantment.value().canEnchant(itemStack))
			.filter(enchantment -> currentEnchantments.getLevel(enchantment) == 0)
			.filter(enchantment -> currentEnchantments.keySet().stream()
				.allMatch(existing -> Enchantment.areCompatible(existing, enchantment)))
			.sorted(Comparator.comparing(enchantment -> enchantment.value().description().getString()))
			.toList();
	}

	public static int enchantmentCount(ItemStack itemStack) {
		return itemStack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).size();
	}

	public static boolean isAtEnchantmentLimit(ItemStack itemStack) {
		return EnchantingBalanceConfig.appliesTo(itemStack)
			&& enchantmentCount(itemStack) >= EnchantingBalanceConfig.getMaxEnchantments(itemStack);
	}
}
