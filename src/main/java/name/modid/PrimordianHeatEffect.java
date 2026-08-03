package name.modid;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public class PrimordianHeatEffect extends MobEffect {
	public static final int LAVA_OCEAN_SURFACE_Y = 31;
	public static final int FIRST_LEVEL_MAX_Y = LAVA_OCEAN_SURFACE_Y + 45;

	public PrimordianHeatEffect() {
		super(MobEffectCategory.HARMFUL, 0xE75B22);
	}

	public static int strengthAt(double y) {
		if (y <= LAVA_OCEAN_SURFACE_Y) {
			return 1;
		}
		return y <= FIRST_LEVEL_MAX_Y ? 0 : -1;
	}
}
