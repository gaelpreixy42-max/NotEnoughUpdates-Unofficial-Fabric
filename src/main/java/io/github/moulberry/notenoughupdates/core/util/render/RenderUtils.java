/*
 * Copyright (C) 2022-2023 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.moulberry.notenoughupdates.core.util.render;

import io.github.moulberry.notenoughupdates.compat.Gui;
import io.github.moulberry.notenoughupdates.util.Utils;

/** Sous-ensemble de l'ancien RenderUtils (sans OpenGL). */
public class RenderUtils {
	public static void drawTexturedRect(float x, float y, float width, float height) {
		Utils.drawTexturedRect(x, y, width, height);
	}

	public static void drawTexturedRect(float x, float y, float width, float height, int filter) {
		Utils.drawTexturedRect(x, y, width, height, filter);
	}

	public static void drawStringCenteredScaledMaxWidth(String str, float x, float y, boolean shadow, int len, int colour) {
		TextRenderUtils.drawStringCenteredScaledMaxWidth(str, x, y, shadow, len, colour);
	}

	public static void drawFloatingRectDark(int x, int y, int width, int height) {
		drawFloatingRectDark(x, y, width, height, true);
	}

	public static void drawFloatingRectDark(int x, int y, int width, int height, boolean shadow) {
		int main = 0xf0202026;
		int light = 0xff303036;
		int dark = 0xff101016;
		Gui.drawRect(x, y, x + 1, y + height, light);
		Gui.drawRect(x + 1, y, x + width, y + 1, light);
		Gui.drawRect(x + width - 1, y + 1, x + width, y + height, dark);
		Gui.drawRect(x + 1, y + height - 1, x + width - 1, y + height, dark);
		Gui.drawRect(x + 1, y + 1, x + width - 1, y + height - 1, main);
		if (shadow) {
			Gui.drawRect(x + width, y + 2, x + width + 2, y + height + 2, 0x70000000);
			Gui.drawRect(x + 2, y + height, x + width, y + height + 2, 0x70000000);
		}
	}
}
