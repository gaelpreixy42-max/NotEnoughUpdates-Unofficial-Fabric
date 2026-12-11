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

package io.github.moulberry.notenoughupdates.compat;

import io.github.moulberry.notenoughupdates.util.Utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

/** Facade sur la police de Minecraft avec les noms de methodes de l'ancien FontRenderer. */
public class FontRenderer {
	public static final FontRenderer INSTANCE = new FontRenderer();
	public final int FONT_HEIGHT = 9;

	private Font f() { return Minecraft.getInstance().font; }

	public int getStringWidth(String s) { return f().width(Utils.legacy(s)); }

	public int getCharWidth(char c) { return f().width(String.valueOf(c)); }

	public int drawString(String s, int x, int y, int color) { return draw(s, x, y, color, false); }

	public int drawString(String s, float x, float y, int color, boolean shadow) { return draw(s, (int) x, (int) y, color, shadow); }

	public int drawStringWithShadow(String s, float x, float y, int color) { return draw(s, (int) x, (int) y, color, true); }

	private int draw(String s, int x, int y, int color, boolean shadow) {
		Utils.graphics().text(f(), Utils.legacy(s), x, y, (color >>> 24) == 0 ? color | 0xFF000000 : color, shadow);
		return x + getStringWidth(s);
	}

	public String trimStringToWidth(String s, int width) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			if (getStringWidth(sb.toString() + s.charAt(i)) > width) break;
			sb.append(s.charAt(i));
		}
		return sb.toString();
	}
}
