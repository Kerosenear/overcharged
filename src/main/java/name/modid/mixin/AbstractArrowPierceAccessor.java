package name.modid.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractArrow.class)
public interface AbstractArrowPierceAccessor {
	@Invoker("setPierceLevel")
	void overcharged$setPierceLevel(byte pierceLevel);
}
