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

/**
 * Remplace org.lwjgl.input.Mouse (LWJGL 2). Les coordonnees sont celles de la fenetre physique, origine en bas a gauche,
 * comme dans l'original ; elles sont reconstruites depuis les coordonnees GUI fournies par les evenements d'ecran.
 */
public final class Mouse {
	private Mouse() {}

	private static double guiX, guiY;
	private static int eventButton = -1;
	private static boolean eventState;
	private static int dWheel;
	private static final boolean[] DOWN = new boolean[16];

	public static void setPosition(double x, double y) { guiX = x; guiY = y; }

	public static double getScaledX() { return guiX; }

	public static double getScaledY() { return guiY; }

	public static void setButtonEvent(int button, boolean state) {
		eventButton = button;
		eventState = state;
		if (button >= 0 && button < DOWN.length) DOWN[button] = state;
	}

	public static void setScroll(double amount) { dWheel = (int) Math.signum(amount) * 120; }

	private static int scale() { return Minecraft.getInstance().getWindow().getGuiScale(); }

	public static int getX() { return (int) (guiX * scale()); }

	public static int getY() { return Minecraft.getInstance().getWindow().getHeight() - 1 - (int) (guiY * scale()); }

	public static int getEventButton() { return eventButton; }

	public static boolean getEventButtonState() { return eventState; }

	public static int getDWheel() { return getEventDWheel(); }

	public static int getEventDWheel() { int d = dWheel; dWheel = 0; return d; }

	public static boolean isButtonDown(int button) { return button >= 0 && button < DOWN.length && DOWN[button]; }
}
