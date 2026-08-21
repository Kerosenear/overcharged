package name.modid;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Applies one permanently visible locked heart for every cursed armor piece. */
public final class CurseOfFragilityEnchantment {
	public static final ResourceKey<Enchantment> KEY = ResourceKey.create(
		Registries.ENCHANTMENT,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "curse_of_fragility")
	);
	private CurseOfFragilityEnchantment() {
	}

	public static int equippedLevel(net.minecraft.world.entity.LivingEntity entity) {
		Holder<Enchantment> enchantment = entity.registryAccess()
			.registryOrThrow(Registries.ENCHANTMENT)
			.getHolder(KEY)
			.orElse(null);
		if (enchantment == null) {
			return 0;
		}
		int total = 0;
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack stack = entity.getItemBySlot(slot);
			ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
			total += enchantments.getLevel(enchantment);
		}
		return total;
	}
}
