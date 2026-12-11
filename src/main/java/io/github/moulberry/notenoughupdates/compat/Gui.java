package io.github.moulberry.notenoughupdates.compat;

import io.github.moulberry.notenoughupdates.util.Utils;

/** Remplace net.minecraft.client.gui.Gui : classe de base offrant drawRect. */
public class Gui {
	public static void drawRect(int left, int top, int right, int bottom, int color) {
		Utils.drawRect(left, top, right, bottom, color);
	}
}
