package name.modid.mixin;

import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BrewingStandBlockEntity.class)
public interface BrewingStandBlockEntityAccessor {
	@Accessor("dataAccess")
	ContainerData overcharged$getDataAccess();

	@Accessor("brewTime")
	int overcharged$getBrewTime();

	@Accessor("brewTime")
	void overcharged$setBrewTime(int brewTime);

	@Accessor("fuel")
	int overcharged$getFuel();

	@Accessor("fuel")
	void overcharged$setFuel(int fuel);
}
