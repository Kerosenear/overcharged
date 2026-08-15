package name.modid.mixin;

import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewingStandMenu.class)
public class BrewingStandMenuMixin {
	private static final int FIRST_HIDDEN_ROW_SLOT = 23;
	private static final int FIRST_HOTBAR_SLOT = 32;
	private static final int MENU_SLOT_COUNT = 41;
	private static final int HIDDEN_SLOT_Y = -10000;
	private static final int HOTBAR_Y = 124;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void hideThirdInventoryRow(CallbackInfo callbackInfo) {
		var slots = ((AbstractContainerMenuAccessor) (Object) this).overcharged$getSlots();
		if (slots.size() != MENU_SLOT_COUNT) {
			return;
		}
		for (int index = FIRST_HIDDEN_ROW_SLOT; index < FIRST_HOTBAR_SLOT; index++) {
			replaceSlot(slots, index, HIDDEN_SLOT_Y);
		}
		for (int index = FIRST_HOTBAR_SLOT; index < MENU_SLOT_COUNT; index++) {
			replaceSlot(slots, index, HOTBAR_Y);
		}
	}

	private static void replaceSlot(java.util.List<Slot> slots, int index, int y) {
		Slot original = slots.get(index);
		Slot replacement = new Slot(original.container, original.getContainerSlot(), original.x, y);
		replacement.index = index;
		slots.set(index, replacement);
	}
}
