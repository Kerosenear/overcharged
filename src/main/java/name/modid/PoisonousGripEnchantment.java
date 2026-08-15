package name.modid;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.core.component.DataComponents;

public final class PoisonousGripEnchantment {
	public static final ResourceKey<Enchantment> KEY = ResourceKey.create(
		Registries.ENCHANTMENT,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "poisonous_grip")
	);

	private PoisonousGripEnchantment() {
	}

	public static void apply(ServerPlayer attacker, LivingEntity target) {
		ItemStack weapon = attacker.getMainHandItem();
		String sourceKey = sourceKey(weapon);
		if (sourceKey == null || !attacker.getRandom().nextBoolean()) {
			return;
		}

		Holder<Enchantment> enchantment = attacker.registryAccess()
			.registryOrThrow(Registries.ENCHANTMENT)
			.getHolder(KEY)
			.orElse(null);
		if (enchantment == null) {
			return;
		}
		ItemEnchantments enchantments = weapon.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		int level = enchantments.getLevel(enchantment);
		if (level > 0) {
			PoisonManager.applyWeaponPoison(target, attacker, sourceKey, level);
		}
	}

	public static ItemStack createBook(Holder<Enchantment> enchantment, int level) {
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		enchantments.set(enchantment, level);
		book.set(DataComponents.STORED_ENCHANTMENTS, enchantments.toImmutable());
		return book;
	}

	private static String sourceKey(ItemStack weapon) {
		if (weapon.getItem() instanceof SwordItem) {
			return "overcharged:poisonous_grip_sword";
		}
		if (weapon.getItem() instanceof AxeItem) {
			return "overcharged:poisonous_grip_axe";
		}
		return null;
	}
}
