package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class EncroachingDarknessEffect extends MobEffect {
	public EncroachingDarknessEffect() {
		super(MobEffectCategory.HARMFUL, 0x24212B);
		addAttributeModifier(
			Attributes.MOVEMENT_SPEED,
			ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "encroaching_darkness_movement_speed"),
			-0.10D,
			AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
		);
		addAttributeModifier(
			Attributes.BLOCK_BREAK_SPEED,
			ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "encroaching_darkness_block_break_speed"),
			-0.20D,
			AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
		);
	}
}
