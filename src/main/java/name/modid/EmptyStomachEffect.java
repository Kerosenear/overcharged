package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class EmptyStomachEffect extends MobEffect {
	public EmptyStomachEffect() {
		super(MobEffectCategory.HARMFUL, 0x75604F);
		addAttributeModifier(
			Attributes.MOVEMENT_SPEED,
			ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "empty_stomach_movement_speed"),
			-0.10D,
			AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
		);
	}
}
