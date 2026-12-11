package io.github.moulberry.notenoughupdates.compat;

import io.github.moulberry.notenoughupdates.util.Utils;

/** Remplace net.minecraft.client.gui.ScaledResolution : valeurs de l'echelle GUI courante. */
public class ScaledResolution {
	private final int width, height, factor;

	public ScaledResolution(net.minecraft.client.Minecraft mc) {
		var s = Utils.peekGuiScale();
		width = s.getScaledWidth();
		height = s.getScaledHeight();
		factor = s.getScaleFactor();
	}

	public int getScaledWidth() { return width; }

	public int getScaledHeight() { return height; }

	public int getScaleFactor() { return factor; }
}
