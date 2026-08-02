package name.modid.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CraftingMenu.class)
public class CraftingMenuLeatherRepairMixin {
	@Inject(method = "slotChangedCraftingGrid", at = @At("TAIL"))
	private static void createLeatherArmorRepairResult(
		AbstractContainerMenu menu,
		Level level,
		Player player,
		CraftingContainer craftSlots,
		ResultContainer resultSlots,
		RecipeHolder<CraftingRecipe> lastRecipe,
		CallbackInfo callbackInfo
	) {
		if (level.isClientSide) {
			return;
		}
		ItemStack armor = ItemStack.EMPTY;
		boolean hasLeather = false;
		boolean hasString = false;
		int occupiedSlots = 0;
		for (int slot = 0; slot < craftSlots.getContainerSize(); slot++) {
			ItemStack stack = craftSlots.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			occupiedSlots++;
			if (isLeatherArmor(stack) && armor.isEmpty()) {
				armor = stack;
			} else if (stack.is(Items.LEATHER) && !hasLeather) {
				hasLeather = true;
			} else if (stack.is(Items.STRING) && !hasString) {
				hasString = true;
			}
		}
		if (occupiedSlots != 3 || armor.isEmpty() || !hasLeather || !hasString) {
			return;
		}
		ItemStack repairedArmor = armor.copyWithCount(1);
		repairedArmor.setDamageValue(0);
		resultSlots.setItem(0, repairedArmor);
		menu.setRemoteSlot(0, repairedArmor);
		ServerPlayer serverPlayer = (ServerPlayer) player;
		serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(
			menu.containerId,
			menu.incrementStateId(),
			0,
			repairedArmor
		));
	}

	private static boolean isLeatherArmor(ItemStack stack) {
		return stack.is(Items.LEATHER_HELMET)
			|| stack.is(Items.LEATHER_CHESTPLATE)
			|| stack.is(Items.LEATHER_LEGGINGS)
			|| stack.is(Items.LEATHER_BOOTS);
	}
}
