package io.github.moulberry.notenoughupdates.core.util.render;

import io.github.moulberry.notenoughupdates.util.Utils;

/** Port partiel de TextRenderUtils : delegue aux methodes equivalentes de Utils. */
public class TextRenderUtils {
	public static void drawStringScaled(String str, float x, float y, boolean shadow, int colour, float factor) {
		Utils.drawStringScaled(str, x, y, shadow, colour, factor);
	}

	public static void drawStringCenteredScaledMaxWidth(String str, float x, float y, boolean shadow, int len, int colour) {
		Utils.drawStringCenteredScaledMaxWidth(str, x, y, shadow, len, colour);
	}

	public static void drawStringScaledMaxWidth(String str, float x, float y, boolean shadow, int len, int colour) {
		Utils.drawStringScaledMaxWidth(str, x, y, shadow, len, colour);
	}
}
