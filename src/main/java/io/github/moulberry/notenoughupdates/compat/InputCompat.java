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

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;

/**
 * Convertit les codes d'entree de Minecraft vers la convention de l'original (codes clavier GLFW, boutons de souris
 * 0 = gauche, 1 = droit, 2 = milieu). 26.2 utilise deja GLFW ; 26.3 utilise des scancodes SDL et des boutons numerotes
 * a partir de 1, d'ou la table construite par reflexion sur InputConstants.KEY_* / Keyboard.KEY_*.
 */
public final class InputCompat {
	private InputCompat() {}

	/** Vrai a partir de 26.3 (SDL3). La 26.2 a deja MOUSE_BUTTON_LEFT : on regarde le type de touche, renomme en 26.3. */
	public static final boolean SDL = java.util.Arrays.stream(InputConstants.Type.values()).anyMatch(t -> t.name().equals("KEYBOARD"));
	private static final Map<Integer, Integer> NATIVE_TO_GLFW = new HashMap<>();
	private static final Map<Integer, Integer> GLFW_TO_NATIVE = new HashMap<>();

	static {
		if (SDL) {
			for (Field f : InputConstants.class.getFields()) {
				if (!f.getName().startsWith("KEY_") || f.getType() != int.class || !Modifier.isStatic(f.getModifiers())) continue;
				try {
					int nat = f.getInt(null);
					int glfw = Keyboard.class.getField(alias(f.getName())).getInt(null);
					NATIVE_TO_GLFW.putIfAbsent(nat, glfw);
					GLFW_TO_NATIVE.putIfAbsent(glfw, nat);
				} catch (ReflectiveOperationException ignored) {
				}
			}
		}
	}

	/** Noms differents entre InputConstants et Keyboard (LWJGL2). */
	private static String alias(String name) {
		return switch (name) {
			case "KEY_BACKSPACE" -> "KEY_BACK";
			case "KEY_LALT" -> "KEY_LMENU";
			case "KEY_RALT" -> "KEY_RMENU";
			case "KEY_PAGEUP" -> "KEY_PRIOR";
			case "KEY_PAGEDOWN" -> "KEY_NEXT";
			default -> name;
		};
	}

	/** Touche d'un evenement clavier, en code GLFW. */
	public static int key(KeyEvent e) {
		return fromNativeKey(e.key());
	}

	public static int fromNativeKey(int nat) {
		return SDL ? NATIVE_TO_GLFW.getOrDefault(nat, 0) : nat;
	}

	public static int toNativeKey(int glfw) {
		return SDL ? GLFW_TO_NATIVE.getOrDefault(glfw, InputConstants.UNKNOWN.getValue()) : glfw;
	}

	/** Bouton d'un evenement souris, en numerotation de l'original. */
	public static int button(MouseButtonEvent e) {
		return fromNativeButton(e.button());
	}

	public static int fromNativeButton(int b) {
		if (!SDL) return b;
		return switch (b) {
			case 1 -> 0;
			case 3 -> 1;
			case 2 -> 2;
			case 4 -> 3;
			case 5 -> 4;
			default -> b;
		};
	}

	public static int toNativeButton(int b) {
		if (!SDL) return b;
		return switch (b) {
			case 0 -> 1;
			case 1 -> 3;
			case 2 -> 2;
			case 3 -> 4;
			case 4 -> 5;
			default -> b;
		};
	}

	public static InputConstants.Type keyboardType() {
		return InputConstants.Type.valueOf(SDL ? "KEYBOARD" : "KEYSYM");
	}
}
