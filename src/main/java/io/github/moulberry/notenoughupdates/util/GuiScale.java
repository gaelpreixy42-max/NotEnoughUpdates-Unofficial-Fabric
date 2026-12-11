package io.github.moulberry.notenoughupdates.util;

/** Equivalent moderne de ScaledResolution (1.8.9) : taille de l'ecran pour un facteur d'echelle GUI donne. */
public record GuiScale(int scaleFactor, int scaledWidth, int scaledHeight) {
	public int getScaleFactor() { return scaleFactor; }
	public int getScaledWidth() { return scaledWidth; }
	public int getScaledHeight() { return scaledHeight; }
}
