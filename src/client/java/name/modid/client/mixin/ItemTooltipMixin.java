package name.modid.client.mixin;

import name.modid.EnchantingBalanceConfig;
import name.modid.AdrenalineEnchantment;
import name.modid.FallenKingEnchantment;
import name.modid.FoodBalanceConfig;
import name.modid.LeatherArmorEffects;
import name.modid.NamedItemEffects;
import name.modid.Overcharged;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mixin(ItemStack.class)
public class ItemTooltipMixin {
	private static final Set<String> CREATIVE_TAB_LABELS = Set.of(
		"itemGroup.buildingBlocks", "itemGroup.coloredBlocks", "itemGroup.combat", "itemGroup.consumables",
		"itemGroup.crafting", "itemGroup.foodAndDrink", "itemGroup.functional", "itemGroup.hotbar",
		"itemGroup.ingredients", "itemGroup.inventory", "itemGroup.natural", "itemGroup.op",
		"itemGroup.redstone", "itemGroup.search", "itemGroup.spawnEggs", "itemGroup.tools", "itemGroup.overcharged"
	);

	@Inject(method = "getTooltipLines", at = @At("RETURN"))
	private void addConfiguredDescription(
		Item.TooltipContext context,
		Player player,
		TooltipFlag tooltipFlag,
		CallbackInfoReturnable<List<Component>> callbackInfo
	) {
		ItemStack stack = (ItemStack) (Object) this;
		ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
		String baseKey = "tooltip." + itemId.getNamespace() + "." + itemId.getPath();
		List<Component> tooltip = callbackInfo.getReturnValue();
		tooltip.removeIf(ItemTooltipMixin::isCreativeTabLabel);
		addTooltipLine(tooltip, baseKey);
		for (int line = 1; I18n.exists(baseKey + "." + line); line++) {
			addTooltipLine(tooltip, baseKey + "." + line);
		}
		addFoodDetails(tooltip, stack, stack.get(DataComponents.FOOD));
		addPotionTrapDetails(tooltip, stack, context, player, tooltipFlag);
		removePoisonDuration(tooltip, stack);
		addLeatherArmorDetails(tooltip, stack);
		addCurrentAttackDamage(tooltip, stack, player);
		addEnchantmentSlots(tooltip, stack);
	}

	/** Adds the current player-side melee output to the normal item damage line. */
	private static void addCurrentAttackDamage(List<Component> tooltip, ItemStack stack, Player player) {
		if (player == null) {
			return;
		}
		var attackDamage = player.getAttribute(Attributes.ATTACK_DAMAGE);
		if (attackDamage == null) {
			return;
		}
		double currentDamage = calculateDamageWithItem(player, stack)
			+ FallenKingEnchantment.damageBonus(player, stack)
			+ AdrenalineEnchantment.damageBonus(player, stack);
		String attackDamageName = I18n.get(Attributes.ATTACK_DAMAGE.value().getDescriptionId());
		for (int index = 0; index < tooltip.size(); index++) {
			Component line = tooltip.get(index);
			if (line.getString().endsWith(attackDamageName)) {
				tooltip.set(index, line.copy().append(Component.literal(String.format(
					java.util.Locale.ROOT, " (%.1f)", currentDamage
				)).withStyle(ChatFormatting.GREEN)));
				return;
			}
		}
	}

	/** Calculates the fully charged, target-independent melee damage as if {@code stack} were held. */
	private static double calculateDamageWithItem(Player player, ItemStack stack) {
		var attackDamage = player.getAttribute(Attributes.ATTACK_DAMAGE);
		ItemStack heldStack = player.getMainHandItem();
		if (stack == heldStack) {
			return attackDamage.getValue();
		}

		Set<ResourceLocation> heldModifierIds = new java.util.HashSet<>();
		heldStack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
			if (attribute.equals(Attributes.ATTACK_DAMAGE)) {
				heldModifierIds.add(modifier.id());
			}
		});
		heldModifierIds.add(ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "wooden_sword_damage"));

		Map<ResourceLocation, AttributeModifier> modifiers = new LinkedHashMap<>();
		for (AttributeModifier modifier : attackDamage.getModifiers()) {
			if (!heldModifierIds.contains(modifier.id())) {
				modifiers.put(modifier.id(), modifier);
			}
		}
		stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
			if (attribute.equals(Attributes.ATTACK_DAMAGE)) {
				modifiers.put(modifier.id(), modifier);
			}
		});
		if (stack.is(Items.WOODEN_SWORD)) {
			modifiers.put(
				ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "wooden_sword_damage"),
				new AttributeModifier(
					ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "wooden_sword_damage"),
					NamedItemEffects.isTrainingSword(stack) ? -2.0D : 2.0D,
					AttributeModifier.Operation.ADD_VALUE
				)
			);
		}

		double base = attackDamage.getBaseValue();
		double added = base;
		for (AttributeModifier modifier : modifiers.values()) {
			if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
				added += modifier.amount();
			}
		}
		double multipliedBase = added;
		for (AttributeModifier modifier : modifiers.values()) {
			if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
				multipliedBase += base * modifier.amount();
			}
		}
		double result = multipliedBase;
		for (AttributeModifier modifier : modifiers.values()) {
			if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
				result *= 1.0D + modifier.amount();
			}
		}
		return Attributes.ATTACK_DAMAGE.value().sanitizeValue(result);
	}

	private static void addLeatherArmorDetails(List<Component> tooltip, ItemStack stack) {
		if (LeatherArmorEffects.isLeatherArmor(stack)) {
			tooltip.add(Component.literal("+2% speed boost").withStyle(ChatFormatting.GREEN));
		}
	}

	private static void addNamedItemEffect(List<Component> tooltip, ItemStack stack, int insertionIndex) {
		if (!NamedItemEffects.hasNamedEffect(stack)) {
			return;
		}
		if (!tooltip.isEmpty()) {
			tooltip.set(0, tooltip.getFirst().copy().withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		List<String> wrapped = wrapText(NamedItemEffects.getNamedEffectDescription(stack), 220);
		List<Component> effectLines = new ArrayList<>();
		for (int index = 0; index < wrapped.size(); index++) {
			String prefix = index == 0 ? "\u25CF " : "  ";
			effectLines.add(Component.literal(prefix + wrapped.get(index)).withStyle(ChatFormatting.RED));
		}
		tooltip.addAll(Math.min(insertionIndex, tooltip.size()), effectLines);
	}

	private static void addEnchantmentSlots(List<Component> tooltip, ItemStack stack) {
		if (!EnchantingBalanceConfig.appliesTo(stack)) {
			addNamedItemEffect(tooltip, stack, Math.min(1, tooltip.size()));
			return;
		}

		ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
		List<Component> applied = enchantments.keySet().stream()
			.sorted(Comparator.comparing(enchantment -> enchantment.value().description().getString()))
			.map(enchantment -> Enchantment.getFullname(enchantment, enchantments.getLevel(enchantment)))
			.toList();
		Set<String> appliedNames = applied.stream().map(Component::getString).collect(java.util.stream.Collectors.toSet());
		int insertionIndex = Math.min(1, tooltip.size());
		for (int index = tooltip.size() - 1; index >= 0; index--) {
			if (appliedNames.contains(tooltip.get(index).getString())) {
				insertionIndex = index;
				tooltip.remove(index);
			}
		}

		List<Component> slots = new ArrayList<>();
		for (int slot = 0; slot < EnchantingBalanceConfig.getMaxEnchantments(stack); slot++) {
			if (slot < applied.size()) {
				slots.add(Component.literal("\u25CF ").withStyle(ChatFormatting.GREEN).append(applied.get(slot)));
				continue;
			}
			int requiredLevel = EnchantingBalanceConfig.getRequiredLevel(stack, slot);
			String text = requiredLevel > 0 ? "no enchantment (lvl " + requiredLevel + ")" : "no enchantment";
			slots.add(Component.literal("\u25CB " + text).withStyle(ChatFormatting.DARK_GRAY));
		}
		tooltip.addAll(insertionIndex, slots);
		addNamedItemEffect(tooltip, stack, insertionIndex + slots.size());
	}

	private static boolean isCreativeTabLabel(Component line) {
		String text = line.getString();
		return CREATIVE_TAB_LABELS.stream().anyMatch(key -> text.equals(I18n.get(key)));
	}

	private static void addTooltipLine(List<Component> tooltip, String translationKey) {
		if (!I18n.exists(translationKey)) {
			return;
		}
		for (String line : wrapText(I18n.get(translationKey), 220)) {
			tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
		}
	}

	private static List<String> wrapText(String text, int maxWidth) {
		if (text.isBlank()) {
			return List.of();
		}
		List<String> lines = new ArrayList<>();
		StringBuilder currentLine = new StringBuilder();
		for (String word : text.split("\\s+")) {
			String candidate = currentLine.isEmpty() ? word : currentLine + " " + word;
			if (!currentLine.isEmpty() && Minecraft.getInstance().font.width(candidate) > maxWidth) {
				lines.add(currentLine.toString());
				currentLine.setLength(0);
			}
			if (!currentLine.isEmpty()) {
				currentLine.append(' ');
			}
			currentLine.append(word);
		}
		if (!currentLine.isEmpty()) {
			lines.add(currentLine.toString());
		}
		return lines;
	}

	private static void addFoodDetails(List<Component> tooltip, ItemStack stack, FoodProperties foodProperties) {
		if (foodProperties == null) {
			return;
		}
		FoodBalanceConfig.FoodSettings settings = FoodBalanceConfig.getSettings(stack, foodProperties);
		tooltip.add(Component.literal(FoodBalanceConfig.formatDuration(settings)).withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.literal(String.format(java.util.Locale.ROOT, "+%.2f HP/s", settings.healthPerSecond())).withStyle(ChatFormatting.RED));
		for (String effect : settings.effects()) {
			tooltip.add(Component.literal(effect).withStyle(ChatFormatting.DARK_PURPLE));
		}
	}

	private static void addPotionTrapDetails(
		List<Component> tooltip, ItemStack stack, Item.TooltipContext context, Player player, TooltipFlag tooltipFlag
	) {
		if (!stack.is(Overcharged.POTION_TRAP)) {
			return;
		}
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		if (contents == null) {
			return;
		}
		ItemStack potion = new ItemStack(Items.POTION);
		potion.set(DataComponents.POTION_CONTENTS, contents);
		List<Component> potionTooltip = potion.getTooltipLines(context, player, tooltipFlag);
		if (potionTooltip.size() > 1) {
			tooltip.addAll(potionTooltip.subList(1, potionTooltip.size()));
		}
	}

	private static void removePoisonDuration(List<Component> tooltip, ItemStack stack) {
		PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
		if (contents == null || !hasPoisonEffect(contents)) {
			return;
		}
		String poisonName = I18n.get(MobEffects.POISON.value().getDescriptionId());
		for (int index = 0; index < tooltip.size(); index++) {
			Component line = tooltip.get(index);
			String text = line.getString();
			int durationStart = text.lastIndexOf(" (");
			if (text.startsWith(poisonName) && durationStart > 0 && text.endsWith(")")) {
				tooltip.set(index, Component.literal(text.substring(0, durationStart)).withStyle(line.getStyle()));
			}
		}
	}

	private static boolean hasPoisonEffect(PotionContents contents) {
		for (var effect : contents.getAllEffects()) {
			if (effect.is(MobEffects.POISON)) {
				return true;
			}
		}
		return false;
	}
}
