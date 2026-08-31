package name.modid;

/** Physical strata, not the section-aligned generation buffer or build limit.
 * The lower shell/lava/megastucture are intentionally independent of this offset. */
public final class NetherVerticalLayout {
	public static final int UPPER_OFFSET = 35;
	public static final int CEILING_TOP = 191 + UPPER_OFFSET;
	public static final int NOISE_HEIGHT = (CEILING_TOP + 1 + 15) / 16 * 16;
	public static final int CEILING_ROOT = 183 + UPPER_OFFSET;
	public static final int MIN_CEILING_ANCHOR = 150 + UPPER_OFFSET;
	public static final int MIN_LANCE_TIP = 114 + UPPER_OFFSET;
	public static final int UPPER_PLATFORM_ROOT = 125 + UPPER_OFFSET;
	public static final int MIN_UPPER_PLATFORM_ANCHOR = 75 + UPPER_OFFSET;
	public static final int PORTAL_SEARCH_TOP = 110 + UPPER_OFFSET;
	public static final int PORTAL_FALLBACK_Y = 90 + UPPER_OFFSET;
	private NetherVerticalLayout() {}
}
