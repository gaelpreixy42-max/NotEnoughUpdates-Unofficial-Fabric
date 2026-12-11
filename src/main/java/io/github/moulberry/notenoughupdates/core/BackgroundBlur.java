package io.github.moulberry.notenoughupdates.core;

import io.github.moulberry.notenoughupdates.util.Utils;

/** Le flou d'arriere-plan (shader) n'est pas porte : on dessine un voile sombre a la place. */
public class BackgroundBlur {
	public static void markDirty() {}

	public static void renderBlurredBackground(float blurStrength, int screenWidth, int screenHeight, int x, int y, int blurWidth, int blurHeight) {
		var g = Utils.graphics();
		if (g != null) g.fill(x, y, x + blurWidth, y + blurHeight, 0x90101820);
	}

	public static void renderBlurredBackground(float blurStrength, int screenWidth, int screenHeight, int x, int y, int blurWidth, int blurHeight, boolean ignored) {
		renderBlurredBackground(blurStrength, screenWidth, screenHeight, x, y, blurWidth, blurHeight);
	}
}
