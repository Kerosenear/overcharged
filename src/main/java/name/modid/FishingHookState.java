package name.modid;

/** Server-only state added to vanilla fishing bobbers by {@code FishingHookMixin}. */
public interface FishingHookState {
	void overcharged$setLavaCapable(boolean lavaCapable);

	boolean overcharged$isLavaCapable();

	void overcharged$catchWake();

	boolean overcharged$hasCaughtWake();

	void overcharged$keepCatchAlive();

	void overcharged$suppressVanillaBite();

	boolean overcharged$markWrongFluid();
}
