package name.modid.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public class InventoryScreenMixin {
	private static final ResourceLocation SLOT_SPRITE =
		ResourceLocation.withDefaultNamespace("container/slot");
	private static final int[][] EXTRA_CRAFTING_SLOTS = {
		{134, 18},
		{134, 36},
		{98, 54},
		{116, 54},
		{134, 54}
	};

	@ModifyConstant(method = {"init", "method_19891"}, constant = @Constant(intValue = 104))
	private int moveRecipeBookButtonBesideCraftingGrid(int original) {
		return 152;
	}

	@Inject(method = "renderBg", at = @At("TAIL"))
	private void renderExpandedCraftingSlots(
		GuiGraphics graphics,
		float partialTick,
		int mouseX,
		int mouseY,
		CallbackInfo callbackInfo
	) {
		AbstractContainerScreenAccessor screen = (AbstractContainerScreenAccessor) this;
		for (int[] slot : EXTRA_CRAFTING_SLOTS) {
			graphics.blitSprite(
				SLOT_SPRITE,
				screen.overcharged$getLeftPos() + slot[0] - 1,
				screen.overcharged$getTopPos() + slot[1] - 1,
				18,
				18
			);
		}
	}
}
