/*
 * Copyright (C) 2022-2026 NotEnoughUpdates contributors and NotEnoughUpdates-Unofficial-Fabric contributors
 *
 * This file is part of NotEnoughUpdates-Unofficial-Fabric, an unofficial and modified port of NotEnoughUpdates
 * to Minecraft 26.x on Fabric. It is not affiliated with Moulberry or the NotEnoughUpdates team.
 *
 * NotEnoughUpdates-Unofficial-Fabric is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates-Unofficial-Fabric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates-Unofficial-Fabric. If not, see <https://www.gnu.org/licenses/>.
 */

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
