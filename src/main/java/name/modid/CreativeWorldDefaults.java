package name.modid;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.ServerLevelData;

/** Initial settings only: saved gamerules keep new creative worlds sunny after reopening. */
public final class CreativeWorldDefaults {
	private CreativeWorldDefaults() {}

	public static void apply(ServerLevelData data, MinecraftServer server) {
		if (data.isInitialized() || data.getGameType() != GameType.CREATIVE) return;
		data.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
		data.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
		data.setDayTime(6000L);
		data.setRaining(false);
		data.setThundering(false);
		data.setRainTime(0);
		data.setThunderTime(0);
		data.setClearWeatherTime(0);
	}
}
