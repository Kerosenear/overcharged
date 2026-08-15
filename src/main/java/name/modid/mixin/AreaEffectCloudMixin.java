package name.modid.mixin;

import name.modid.PoisonSourceHolder;
import net.minecraft.world.entity.AreaEffectCloud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AreaEffectCloud.class)
public class AreaEffectCloudMixin implements PoisonSourceHolder {
	@Unique
	private String overcharged$poisonSourceKey;

	@Override
	public String overcharged$getPoisonSourceKey() {
		return overcharged$poisonSourceKey;
	}

	@Override
	public void overcharged$setPoisonSourceKey(String sourceKey) {
		overcharged$poisonSourceKey = sourceKey;
	}
}
