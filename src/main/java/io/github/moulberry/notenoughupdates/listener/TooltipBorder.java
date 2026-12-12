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

package io.github.moulberry.notenoughupdates.listener;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.neu.unofficial.util.LegacyText;

/** Couleur dominante du nom de l'objet, reprise en bordure de son infobulle. */
public final class TooltipBorder {
	private TooltipBorder() {}

	private static final int[] PALETTE = {
		0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
		0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
	};

	private static int pending = -1;
	private static long pendingAt = 0;

	public static void capture(Component name) {
		pending = -1;
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu.config == null || !neu.config.tooltipTweaks.tooltipBorderColours) return;
		String legacy = LegacyText.toLegacy(name);
		int[] count = new int[16];
		int current = 15;
		for (int i = 0; i < legacy.length(); i++) {
			char c = legacy.charAt(i);
			if (c == '§' && i + 1 < legacy.length()) {
				int code = "0123456789abcdef".indexOf(Character.toLowerCase(legacy.charAt(++i)));
				if (code >= 0) current = code;
			} else if (c != ' ') {
				count[current]++;
			}
		}
		int best = 15, most = 0;
		for (int i = 0; i < count.length; i++) {
			if (count[i] > most) {
				most = count[i];
				best = i;
			}
		}
		pending = PALETTE[best];
		pendingAt = System.currentTimeMillis();
	}

	public static void draw(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (pending < 0 || System.currentTimeMillis() - pendingAt > 100) return;
		int alpha = Math.max(0, Math.min(255, NotEnoughUpdates.INSTANCE.config.tooltipTweaks.tooltipBorderOpacity)) << 24;
		// java.awt.Color.darker(), comme l'original
		int top = darker(pending);
		int bottom = (top & 0xFEFEFE) >> 1;
		g.fillGradient(x - 3, y - 2, x - 2, y + h + 2, alpha | top, alpha | bottom);
		g.fillGradient(x + w + 2, y - 2, x + w + 3, y + h + 2, alpha | top, alpha | bottom);
		g.fill(x - 3, y - 3, x + w + 3, y - 2, alpha | top);
		g.fill(x - 3, y + h + 2, x + w + 3, y + h + 3, alpha | bottom);
		pending = -1;
	}

	private static int darker(int rgb) {
		return (int) ((rgb >> 16 & 255) * 0.7) << 16 | (int) ((rgb >> 8 & 255) * 0.7) << 8 | (int) ((rgb & 255) * 0.7);
	}
}
