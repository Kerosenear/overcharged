package name.modid;

/**
 * Marks an animal that entered the world through vanilla breeding.
 */
public interface BredMob {
	boolean overcharged$isBred();

	void overcharged$setBred(boolean bred);
}
