package name.modid.client.mixin;

import name.modid.FoodBalanceConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.food.FoodProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ItemStack.class)
public class ItemTooltipMixin {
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
		addTooltipLine(tooltip, baseKey);
		for (int line = 1; I18n.exists(baseKey + "." + line); line++) {
			addTooltipLine(tooltip, baseKey + "." + line);
		}
		addFoodDetails(tooltip, stack, stack.get(DataComponents.FOOD));
	}

	private static void addTooltipLine(List<Component> tooltip, String translationKey) {
		if (I18n.exists(translationKey)) {
			tooltip.add(Component.translatable(translationKey).withStyle(ChatFormatting.GRAY));
		}
	}

	private static void addFoodDetails(
		List<Component> tooltip,
		ItemStack stack,
		FoodProperties foodProperties
	) {
		if (foodProperties == null) {
			return;
		}

		FoodBalanceConfig.FoodSettings settings = FoodBalanceConfig.getSettings(stack, foodProperties);
		tooltip.add(Component.literal(FoodBalanceConfig.formatDuration(settings))
			.withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.literal(String.format(java.util.Locale.ROOT, "+%.2f HP/s", settings.healthPerSecond()))
			.withStyle(ChatFormatting.RED));

		for (String effect : settings.effects()) {
			tooltip.add(Component.literal(effect).withStyle(ChatFormatting.DARK_PURPLE));
		}
	}
}
