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

/**
 * Remplace io.github.moulberry.notenoughupdates.compat.Keyboard (LWJGL 2, 1.8.9) : memes noms de constantes, mais valeurs GLFW,
 * qui sont celles utilisees par Minecraft 26.x et par MoulConfig modern.
 */
public final class Keyboard {
	private Keyboard() {}

	private static int eventKey;
	private static char eventChar;
	private static boolean eventState;
	private static final java.util.Set<Integer> DOWN = new java.util.HashSet<>();

	/** Appele par les ecouteurs d'ecran : touche pressee (state=true) ou relachee. */
	public static void setEvent(int key, char ch, boolean state) {
		eventKey = key;
		eventChar = ch;
		eventState = state;
		if (state) DOWN.add(key); else DOWN.remove(key);
	}

	public static void clear() { DOWN.clear(); }

	public static int getEventKey() { return eventKey; }

	public static char getEventCharacter() { return eventChar; }

	public static boolean getEventKeyState() { return eventState; }

	/** Etat reel d'une touche ; la signature d'InputConstants.isKeyDown differe entre 26.2 et 26.3. */
	private static boolean physicallyDown(int key) {
		try {
			for (var m : com.mojang.blaze3d.platform.InputConstants.class.getMethods()) {
				if (!m.getName().equals("isKeyDown")) continue;
				int nat = InputCompat.toNativeKey(key);
				Object r = m.getParameterCount() == 1 ? m.invoke(null, nat)
					: m.invoke(null, net.minecraft.client.Minecraft.getInstance().getWindow(), nat);
				return (Boolean) r;
			}
		} catch (ReflectiveOperationException ignored) {
		}
		return DOWN.contains(key);
	}

	public static boolean isKeyDown(int key) {
		// Maj et Ctrl : etat reel du clavier (le suivi par evenements ratait des appuis ou restait bloque).
		var mc = net.minecraft.client.Minecraft.getInstance();
		if (key == KEY_LSHIFT || key == KEY_RSHIFT) return mc.hasShiftDown();
		if (key == KEY_LCONTROL || key == KEY_RCONTROL) return mc.hasControlDown();
		if (key == KEY_LEFT || key == KEY_RIGHT) return physicallyDown(key);
		return DOWN.contains(key);
	}

	public static String getKeyName(int key) {
		if (key >= 65 && key <= 90) return String.valueOf((char) key);
		if (key >= 48 && key <= 57) return String.valueOf((char) key);
		String n = com.mojang.blaze3d.platform.InputConstants.getKey(new net.minecraft.client.input.KeyEvent(InputCompat.toNativeKey(key), 0, 0)).getDisplayName().getString();
		return n;
	}

	public static final int KEY_NONE = 0;
	public static final int KEY_0 = 48, KEY_1 = 49, KEY_2 = 50, KEY_3 = 51, KEY_4 = 52,
		KEY_5 = 53, KEY_6 = 54, KEY_7 = 55, KEY_8 = 56, KEY_9 = 57;
	public static final int KEY_A = 65, KEY_B = 66, KEY_C = 67, KEY_D = 68, KEY_E = 69, KEY_F = 70, KEY_G = 71,
		KEY_H = 72, KEY_I = 73, KEY_J = 74, KEY_K = 75, KEY_L = 76, KEY_M = 77, KEY_N = 78, KEY_O = 79, KEY_P = 80,
		KEY_Q = 81, KEY_R = 82, KEY_S = 83, KEY_T = 84, KEY_U = 85, KEY_V = 86, KEY_W = 87, KEY_X = 88, KEY_Y = 89,
		KEY_Z = 90;
	public static final int KEY_SPACE = 32, KEY_APOSTROPHE = 39, KEY_COMMA = 44, KEY_MINUS = 45, KEY_PERIOD = 46,
		KEY_SLASH = 47, KEY_SEMICOLON = 59, KEY_EQUALS = 61, KEY_LBRACKET = 91, KEY_BACKSLASH = 92, KEY_RBRACKET = 93,
		KEY_GRAVE = 96;
	public static final int KEY_ESCAPE = 256, KEY_RETURN = 257, KEY_TAB = 258, KEY_BACK = 259, KEY_INSERT = 260,
		KEY_DELETE = 261, KEY_RIGHT = 262, KEY_LEFT = 263, KEY_DOWN = 264, KEY_UP = 265, KEY_PRIOR = 266,
		KEY_NEXT = 267, KEY_HOME = 268, KEY_END = 269;
	public static final int KEY_NUMPAD0 = 320, KEY_NUMPAD1 = 321, KEY_NUMPAD2 = 322, KEY_NUMPAD3 = 323, KEY_NUMPAD4 = 324,
		KEY_NUMPAD5 = 325, KEY_NUMPAD6 = 326, KEY_NUMPAD7 = 327, KEY_NUMPAD8 = 328, KEY_NUMPAD9 = 329;
	public static final int KEY_F1 = 290, KEY_F2 = 291, KEY_F3 = 292, KEY_F4 = 293, KEY_F5 = 294, KEY_F6 = 295,
		KEY_F7 = 296, KEY_F8 = 297, KEY_F9 = 298, KEY_F10 = 299, KEY_F11 = 300, KEY_F12 = 301;
	public static final int KEY_LSHIFT = 340, KEY_LCONTROL = 341, KEY_LMENU = 342, KEY_RSHIFT = 344,
		KEY_RCONTROL = 345, KEY_RMENU = 346;
}
