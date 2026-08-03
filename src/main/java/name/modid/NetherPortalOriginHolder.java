package name.modid;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Optional;

public interface NetherPortalOriginHolder {
	void overcharged$setNetherPortalOrigin(ResourceKey<Level> dimension, BlockPos position);

	Optional<NetherPortalOrigin> overcharged$getNetherPortalOrigin();

	record NetherPortalOrigin(ResourceKey<Level> dimension, BlockPos position) {
	}
}
