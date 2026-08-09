package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class LeatherArmorEffects {
	private static final ResourceLocation SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath(
		Overcharged.MOD_ID,
		"leather_armor_speed"
	);

	private LeatherArmorEffects() {
	}

	public static boolean isLeatherArmor(ItemStack stack) {
		return stack.is(Items.LEATHER_HELMET)
			|| stack.is(Items.LEATHER_CHESTPLATE)
			|| stack.is(Items.LEATHER_LEGGINGS)
			|| stack.is(Items.LEATHER_BOOTS);
	}

	public static void tick(ServerPlayer player) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		int pieces = 0;
		for (ItemStack armor : player.getArmorSlots()) {
			if (isLeatherArmor(armor)) {
				pieces++;
			}
		}
		speed.removeModifier(SPEED_MODIFIER_ID);
		if (pieces > 0) {
			speed.addTransientModifier(new AttributeModifier(
				SPEED_MODIFIER_ID,
				pieces * 0.02D,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
			));
		}
	}
}
