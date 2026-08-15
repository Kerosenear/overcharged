package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class DesolationEffect extends MobEffect {
	public DesolationEffect() {
		super(MobEffectCategory.HARMFUL, 0x5A5550);
		addAttributeModifier(
			Attributes.MAX_HEALTH,
			ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "desolation_max_health"),
			-0.5D,
			AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
		);
	}
}
