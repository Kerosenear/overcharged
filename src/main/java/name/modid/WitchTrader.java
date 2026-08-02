package name.modid;

import net.minecraft.world.entity.player.Player;

public interface WitchTrader {
	boolean overcharged$isTradingUnlocked();

	void overcharged$setTradingUnlocked(boolean unlocked);

	void overcharged$openTrading(Player player);
}
