package io.github.moulberry.notenoughupdates.compat;

/** Remplace net.minecraft.util.EnumChatFormatting : toString() donne le code §. */
public enum EnumChatFormatting {
	BLACK('0'), DARK_BLUE('1'), DARK_GREEN('2'), DARK_AQUA('3'), DARK_RED('4'), DARK_PURPLE('5'), GOLD('6'),
	GRAY('7'), DARK_GRAY('8'), BLUE('9'), GREEN('a'), AQUA('b'), RED('c'), LIGHT_PURPLE('d'), YELLOW('e'), WHITE('f'),
	OBFUSCATED('k'), BOLD('l'), STRIKETHROUGH('m'), UNDERLINE('n'), ITALIC('o'), RESET('r');

	private final String code;

	EnumChatFormatting(char c) { code = "\u00a7" + c; }

	@Override
	public String toString() { return code; }

	public static String getTextWithoutFormattingCodes(String text) {
		return text == null ? null : text.replaceAll("(?i)\u00A7.", "");
	}

	public static EnumChatFormatting getValueByName(String name) {
		if (name == null) return null;
		for (EnumChatFormatting f : values()) {
			if (f.name().equalsIgnoreCase(name.replace(" ", "_"))) return f;
		}
		return null;
	}
}
