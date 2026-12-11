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

	public static final boolean SDL = hasField("MOUSE_BUTTON_LEFT");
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

	private static boolean hasField(String name) {
		try {
			InputConstants.class.getField(name);
			return true;
		} catch (NoSuchFieldException e) {
			return false;
		}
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
