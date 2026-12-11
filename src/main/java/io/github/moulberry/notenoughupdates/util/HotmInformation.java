package io.github.moulberry.notenoughupdates.util;

/** Port partiel de HotmInformation : seul le multiplicateur de Quick Forge est necessaire aux recettes. */
public class HotmInformation {
	private static final int[] QUICK_FORGE_MULTIPLIERS = {
		985, 970, 955, 940, 925, 910, 895, 880, 865, 850,
		845, 840, 835, 830, 825, 820, 815, 810, 805, 700
	};

	/** 1000 = 100% du temps restant, 700 = 70%. */
	public static int getQuickForgeMultiplier(int level) {
		if (level <= 0) return 1000;
		return level > 20 ? -1 : QUICK_FORGE_MULTIPLIERS[level - 1];
	}
}
