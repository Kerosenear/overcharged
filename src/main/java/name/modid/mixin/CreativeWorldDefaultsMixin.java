package name.modid.mixin;

import name.modid.CreativeWorldDefaults;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class CreativeWorldDefaultsMixin {
	// Vanilla calls this only inside !levelData.isInitialized(), not on every load
	// or when a player switches an existing survival world to creative mode.
	@Inject(method = "setInitialSpawn", at = @At("RETURN"))
	private static void overcharged$creativeWorldDefaults(
		ServerLevel level, ServerLevelData data, boolean bonusChest, boolean debugWorld, CallbackInfo ci
	) {
		CreativeWorldDefaults.apply(data, level.getServer());
	}
}
