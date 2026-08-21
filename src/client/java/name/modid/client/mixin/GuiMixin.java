package name.modid.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import name.modid.PlayerFoodSlots;
import name.modid.CursedHeartMechanics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {
	@Shadow @Final private static ResourceLocation AIR_SPRITE;
	@Shadow @Final private static ResourceLocation AIR_BURSTING_SPRITE;
	private static final int AIR_BUBBLES_Y_OFFSET = 12;
	private static final ResourceLocation FOOD_SLOTS_SPRITE =
		ResourceLocation.fromNamespaceAndPath("overcharged", "hud/food_slots");
	private static final int FOOD_SLOTS_WIDTH = 62;
	private static final ResourceLocation CURSED_FULL_SPRITE = ResourceLocation.fromNamespaceAndPath("overcharged", "hud/cursed_full");
	private static final ResourceLocation CURSED_HALF_SPRITE = ResourceLocation.fromNamespaceAndPath("overcharged", "hud/cursed_half");
	private static final ResourceLocation CURSED_HARDCORE_FULL_SPRITE = ResourceLocation.fromNamespaceAndPath("overcharged", "hud/cursed_hardcore_full");
	private static final ResourceLocation CURSED_HARDCORE_HALF_SPRITE = ResourceLocation.fromNamespaceAndPath("overcharged", "hud/cursed_hardcore_half");
	private static final ResourceLocation HEART_CONTAINER_SPRITE = ResourceLocation.withDefaultNamespace("hud/heart/container");
	private static final ResourceLocation HEART_CONTAINER_HARDCORE_SPRITE = ResourceLocation.withDefaultNamespace("hud/heart/container_hardcore");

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

	@Redirect(
		method = "renderPlayerHealth",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"
		)
	)
	private void liftAirBubbles(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
		if (sprite.equals(AIR_SPRITE) || sprite.equals(AIR_BURSTING_SPRITE)) {
			y -= AIR_BUBBLES_Y_OFFSET;
		}
		graphics.blitSprite(sprite, x, y, width, height);
	}

	@Inject(method = "renderPlayerHealth", at = @At("TAIL"))
	private void renderLockedHearts(GuiGraphics graphics, CallbackInfo callbackInfo) {
		Player player = Minecraft.getInstance().player;
		if (player == null || player.isCreative()) {
			return;
		}
		float lockedHealth = CursedHeartMechanics.lockedHealth(player);
		if (lockedHealth < 0.5F) {
			return;
		}
		int left = Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2 - 91;
		int bottomRowY = Minecraft.getInstance().getWindow().getGuiScaledHeight() - 39;
		boolean hardcore = Minecraft.getInstance().level != null && Minecraft.getInstance().level.getLevelData().isHardcore();
		ResourceLocation fullSprite = hardcore ? CURSED_HARDCORE_FULL_SPRITE : CURSED_FULL_SPRITE;
		ResourceLocation halfSprite = hardcore ? CURSED_HARDCORE_HALF_SPRITE : CURSED_HALF_SPRITE;
		ResourceLocation containerSprite = hardcore ? HEART_CONTAINER_HARDCORE_SPRITE : HEART_CONTAINER_SPRITE;
		HeartLayout layout = HeartLayout.forPlayer(player, lockedHealth);
		int heart = layout.firstLockedHeartIndex();
		while (lockedHealth >= 2.0F) {
			renderLockedHeart(graphics, containerSprite, fullSprite, left, bottomRowY, heart++, layout.rowHeight());
			lockedHealth -= 2.0F;
		}
		if (lockedHealth >= 0.5F) {
			renderLockedHeart(graphics, containerSprite, halfSprite, left, bottomRowY, heart, layout.rowHeight());
		}
	}

	/**
	 * Vanilla draws armour before health, and receives the health row count as
	 * an argument.  Extend that exact layout instead of moving already-drawn
	 * icons afterwards, so armour remains above every additional cursed row.
	 */
	@ModifyArgs(
		method = "renderPlayerHealth",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Gui;renderArmor(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/entity/player/Player;IIII)V"
		)
	)
	private void makeArmorRespectCursedHeartRows(Args args) {
		Player player = args.get(1);
		if (player.isCreative()) {
			return;
		}
		float lockedHealth = CursedHeartMechanics.lockedHealth(player);
		if (lockedHealth < 0.5F) {
			return;
		}
		HeartLayout layout = HeartLayout.forPlayer(player, lockedHealth);
		args.set(3, layout.totalRows());
		args.set(4, layout.rowHeight());
	}

	private static void renderLockedHeart(
		GuiGraphics graphics,
		ResourceLocation containerSprite,
		ResourceLocation heartSprite,
		int left,
		int bottomRowY,
		int heartIndex,
		int rowHeight
	) {
		int row = heartIndex / 10;
		int column = heartIndex % 10;
		int x = left + column * 8;
		int y = bottomRowY - row * rowHeight;
		graphics.blitSprite(containerSprite, x, y, 9, 9);
		graphics.blitSprite(heartSprite, x, y, 9, 9);
	}

	private record HeartLayout(int firstLockedHeartIndex, int totalRows, int rowHeight) {
		private static HeartLayout forPlayer(Player player, float lockedHealth) {
			int normalHearts = Math.max(1, (int) Math.ceil(player.getMaxHealth() / 2.0F));
			int absorptionHearts = Math.max(0, (int) Math.ceil(player.getAbsorptionAmount() / 2.0F));
			int lockedHearts = Math.max(1, (int) Math.ceil(lockedHealth / 2.0F));
			int totalHearts = normalHearts + absorptionHearts + lockedHearts;
			int totalRows = Math.max(1, (int) Math.ceil(totalHearts / 10.0F));
			int rowHeight = Math.max(10 - (totalRows - 2), 3);
			return new HeartLayout(normalHearts + absorptionHearts, totalRows, rowHeight);
		}
	}
}
