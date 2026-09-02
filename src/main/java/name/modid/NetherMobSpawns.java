package name.modid;

import net.minecraft.world.entity.EntityType;

/** Temporary natural Nether spawn exclusions; existing entities are not deleted. */
public final class NetherMobSpawns {
	private NetherMobSpawns() {}
	public static boolean disabled(EntityType<?> type) {
		return type == EntityType.ZOMBIFIED_PIGLIN || type == EntityType.GHAST || type == EntityType.PIGLIN
			|| type == EntityType.MAGMA_CUBE || type == EntityType.SKELETON;
	}
}
