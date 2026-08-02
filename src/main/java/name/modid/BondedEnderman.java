package name.modid;

import java.util.UUID;

public interface BondedEnderman {
	void overcharged$bondTo(UUID playerId);

	boolean overcharged$isBondedTo(UUID playerId);
}
