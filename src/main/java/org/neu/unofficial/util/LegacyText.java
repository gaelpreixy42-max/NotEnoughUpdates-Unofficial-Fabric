package org.neu.unofficial.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Convertit un texte a l'ancienne (codes {@code §a}, {@code §l}...) en Component moderne. */
public final class LegacyText {
	private LegacyText() {}

	public static MutableComponent toComponent(String text) {
		// Racine non italique : les noms/lores custom sont sinon affiches en italique par defaut.
		MutableComponent root = Component.empty().withStyle(Style.EMPTY.withItalic(false));
		Style style = Style.EMPTY;
		StringBuilder buf = new StringBuilder();
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '\u00a7' && i + 1 < text.length()) {
				if (!buf.isEmpty()) {
					root.append(Component.literal(buf.toString()).withStyle(style));
					buf.setLength(0);
				}
				char code = Character.toLowerCase(text.charAt(++i));
				switch (code) {
					case 'r' -> style = Style.EMPTY;
					case 'l' -> style = style.withBold(true);
					case 'o' -> style = style.withItalic(true);
					case 'n' -> style = style.withUnderlined(true);
					case 'm' -> style = style.withStrikethrough(true);
					case 'k' -> style = style.withObfuscated(true);
					default -> {
						ChatFormatting f = ChatFormatting.getByCode(code);
						// Une couleur reinitialise les formats, comme dans le jeu d'origine.
						if (f != null) style = Style.EMPTY.withColor(f);
					}
				}
			} else {
				buf.append(c);
			}
		}
		if (!buf.isEmpty()) root.append(Component.literal(buf.toString()).withStyle(style));
		return root;
	}

	/** Convertit un Component en texte a codes de couleur « § » (approximation du getFormattedText 1.8.9). */
	public static String toLegacy(net.minecraft.network.chat.Component component) {
		StringBuilder sb = new StringBuilder();
		component.visit((style, text) -> {
			if (text.isEmpty()) return java.util.Optional.empty();
			sb.append("\u00a7r");
			var color = style.getColor();
			if (color != null) {
				String code = codeFor(color.getValue());
				if (code != null) sb.append('\u00a7').append(code);
			}
			if (style.isBold()) sb.append("\u00a7l");
			if (style.isItalic()) sb.append("\u00a7o");
			if (style.isUnderlined()) sb.append("\u00a7n");
			if (style.isStrikethrough()) sb.append("\u00a7m");
			if (style.isObfuscated()) sb.append("\u00a7k");
			sb.append(text);
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return sb.toString();
	}

	private static final int[] PALETTE = {
		0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
		0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
	};

	private static String codeFor(int rgb) {
		for (int i = 0; i < PALETTE.length; i++) if (PALETTE[i] == (rgb & 0xFFFFFF)) return Integer.toHexString(i);
		return null;
	}
}
