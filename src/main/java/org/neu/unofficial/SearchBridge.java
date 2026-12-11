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

package org.neu.unofficial;

import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.compat.Mouse;
import io.github.moulberry.notenoughupdates.overlays.SearchOverlayScreen;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Pont entre les evenements du jeu moderne et SearchOverlayScreen (port direct de l ancien ecran de recherche). */
public class SearchBridge {
	private static SearchOverlayScreen active = null;

	public static boolean isActive(Class<? extends SearchOverlayScreen> type) {
		return active != null && type.isInstance(active);
	}

	private static net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen replacedSign = null;

	public static boolean isSignReplaced(net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen screen) {
		return replacedSign == screen;
	}

	public static void bindSign(net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen screen) {
		replacedSign = screen;
	}

	public static void unbindSign(net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen screen) {
		if (replacedSign == screen) replacedSign = null;
	}

	public static void activate(SearchOverlayScreen overlay) {
		active = overlay;
	}

	public static void deactivate(SearchOverlayScreen overlay) {
		if (active == overlay) active = null;
	}

	public static void render(SearchOverlayScreen overlay, GuiGraphicsExtractor g, int mx, int my) {
		active = overlay;
		Mouse.setPosition(mx, my);
		Utils.beginFrame(g);
		g.nextStratum();
		overlay.draw(mx, my);
	}

	public static void mouse(SearchOverlayScreen overlay, double x, double y, int button, boolean down) {
		Mouse.setPosition(x, y);
		Mouse.setButtonEvent(button, down);
		overlay.handleMouseInput();
	}

	/** Les caracteres imprimables arrivent par chr() ; ici seules les touches de controle sont transmises. */
	public static void key(SearchOverlayScreen overlay, int keyCode) {
		boolean ctrl = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(341) || Keyboard.isKeyDown(345);
		if (keyCode >= 32 && keyCode <= 96 && !ctrl) return;
		Keyboard.setEvent(keyCode, (char) 0, true);
		overlay.keyTyped((char) 0, keyCode);
	}

	public static void chr(SearchOverlayScreen overlay, int codepoint) {
		if (codepoint > 0xFFFF) return;
		Keyboard.setEvent(0, (char) codepoint, true);
		overlay.keyTyped((char) codepoint, 0);
	}
}
