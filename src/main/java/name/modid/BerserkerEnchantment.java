package name.modid;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Grants movement speed while a Berserker tool is held and the player lacks armor. */
public final class BerserkerEnchantment {
	public static final ResourceKey<Enchantment> KEY = ResourceKey.create(
		Registries.ENCHANTMENT,
		ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "berserker")
	);
	private static final ResourceLocation SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID, "berserker_speed"
	);

	private BerserkerEnchantment() {
	}

	public static void tick(ServerPlayer player) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		double bonus = speedBonus(player);
		AttributeModifier current = speed.getModifier(SPEED_MODIFIER_ID);
		if (current != null && current.amount() != bonus) {
			speed.removeModifier(SPEED_MODIFIER_ID);
			current = null;
		}
		if (bonus > 0.0D && current == null) {
			speed.addTransientModifier(new AttributeModifier(
				SPEED_MODIFIER_ID, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
			));
		}
	}

	private static double speedBonus(ServerPlayer player) {
		if (!holdsEnchantment(player)) {
			return 0.0D;
		}
		MobEffectInstance lowArmor = player.getEffect(Overcharged.LOW_ARMOR_EFFECT);
		if (lowArmor == null) {
			return 0.0D;
		}
		return switch (lowArmor.getAmplifier()) {
			case 0 -> 0.10D;
			case 1 -> 0.15D;
			default -> 0.20D;
		};
	}

	private static boolean holdsEnchantment(ServerPlayer player) {
		Holder<Enchantment> enchantment = player.registryAccess()
			.registryOrThrow(Registries.ENCHANTMENT)
			.getHolder(KEY)
			.orElse(null);
		return enchantment != null && (hasEnchantment(player.getMainHandItem(), enchantment)
			|| hasEnchantment(player.getOffhandItem(), enchantment));
	}

	private static boolean hasEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
		return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(enchantment) > 0;
	}

	public static ItemStack createBook(Holder<Enchantment> enchantment) {
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		enchantments.set(enchantment, 1);
		book.set(DataComponents.STORED_ENCHANTMENTS, enchantments.toImmutable());
		return book;
	}
}
