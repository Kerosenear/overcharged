package name.modid.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import name.modid.PlayerFoodSlots;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {
	private static final ResourceLocation FOOD_SLOTS_SPRITE =
		ResourceLocation.fromNamespaceAndPath("overcharged", "hud/food_slots");
	private static final int FOOD_SLOTS_WIDTH = 62;

	@Inject(method = "renderFood", at = @At("HEAD"), cancellable = true)
	private void hideHungerBar(
		GuiGraphics graphics,
		Player player,
		int top,
		int right,
		CallbackInfo callbackInfo
	) {
		PlayerFoodSlots foodSlots = (PlayerFoodSlots) player;
		int startX = right - 0 - FOOD_SLOTS_WIDTH;
		int slotY = top + -13;
		RenderSystem.enableBlend();
		graphics.blitSprite(
			FOOD_SLOTS_SPRITE,
			FOOD_SLOTS_WIDTH,
			22,
			0,
			0,
			startX,
			slotY,
			FOOD_SLOTS_WIDTH,
			22
		);
		RenderSystem.disableBlend();

		for (int slot = 0; slot < PlayerFoodSlots.SLOT_COUNT; slot++) {
			int slotX = startX + 3 + slot * 20;

			ItemStack food = foodSlots.overcharged$getFoodSlot(slot);
			int remainingTicks = foodSlots.overcharged$getFoodTime(slot);
			int initialTicks = foodSlots.overcharged$getFoodInitialTime(slot);
			if (food.isEmpty() || remainingTicks <= 0) {
				continue;
			}

			graphics.renderItem(food, slotX, slotY + 3);
			if (initialTicks > 0 && remainingTicks * 10 <= initialTicks) {
				graphics.fill(slotX - 1, slotY + 2, slotX + 17, slotY + 20, 0x80808080);
			}
			String remainingTime = remainingTicks < 1200
				? Integer.toString((remainingTicks + 19) / 20)
				: Integer.toString((remainingTicks + 1199) / 1200);
			int textX = slotX + 16 - Minecraft.getInstance().font.width(remainingTime);
			graphics.pose().pushPose();
			graphics.pose().translate(0.0F, 0.0F, 300.0F);
			graphics.drawString(
				Minecraft.getInstance().font,
				remainingTime,
				textX,
				slotY + 12,
				0xFFFFFFFF,
				true
			);
			graphics.pose().popPose();
		}
		callbackInfo.cancel();
	}
}
