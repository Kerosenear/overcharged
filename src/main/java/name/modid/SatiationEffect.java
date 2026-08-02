package name.modid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class SatiationEffect extends MobEffect {
	private static final int REGENERATION_INTERVAL = 5 * 20;

	public SatiationEffect() {
		super(MobEffectCategory.BENEFICIAL, 0xD6A84B);
		addAttributeModifier(
			Attributes.MOVEMENT_SPEED,
			ResourceLocation.fromNamespaceAndPath(Overcharged.MOD_ID, "satiation_movement_speed"),
			0.05D,
			AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
		);
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
		return true;
	}

	@Override
	public boolean applyEffectTick(LivingEntity entity, int amplifier) {
		if (!entity.level().isClientSide
			&& entity.tickCount % REGENERATION_INTERVAL == 0
			&& entity.getHealth() < entity.getMaxHealth()) {
			entity.heal(0.5F);
		}
		return true;
	}
}
