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

package io.github.moulberry.notenoughupdates.util;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Gros titre au centre de l'ecran (adapte de SkyblockAddons, licence MIT, BiscuitDevelopment).
 * Pas de titre natif utilise : on dessine nous-memes pour ne pas perturber le titre du serveur.
 */
public class TitleUtil {
	private static final TitleUtil INSTANCE = new TitleUtil();

	public static TitleUtil getInstance() {
		return INSTANCE;
	}

	private String title = null;
	private long titleLifetime = 0;
	private int color = 0xFF0000;

	public void createTitle(String title, int ticks, int color) {
		this.title = title;
		this.titleLifetime = System.nanoTime() + (ticks * 50000000L);
		this.color = color;
	}

	public void render(GuiGraphicsExtractor g) {
		if (title == null) return;
		if (System.nanoTime() >= titleLifetime) {
			titleLifetime = 0;
			title = null;
			return;
		}
		var mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || !NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return;
		int w = mc.getWindow().getGuiScaledWidth();
		int h = mc.getWindow().getGuiScaledHeight();
		var font = mc.font;
		int stringWidth = Math.max(1, font.width(title));
		float scale = 4f;
		if (stringWidth * scale > w * 0.9f) scale = w * 0.9f / stringWidth;
		g.pose().pushMatrix();
		g.pose().translate(w / 2f, h / 2f);
		g.pose().scale(scale, scale);
		g.text(font, title, -stringWidth / 2, -20, color | 0xFF000000, true);
		g.pose().popMatrix();
	}
}
