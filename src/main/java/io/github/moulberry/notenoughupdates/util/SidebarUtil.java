package io.github.moulberry.notenoughupdates.util;

import java.util.List;
import java.util.stream.Collectors;

public class SidebarUtil {
	public static List<String> readSidebarLines() {
		return readSidebarLines(true, true);
	}

	public static List<String> readSidebarLines(boolean cleanColor, boolean cleanSpecialCharacters) {
		List<String> result = SBInfo.readSidebarLines();
		if (cleanColor) result = result.stream().map(Utils::cleanColour).collect(Collectors.toList());
		if (cleanSpecialCharacters) result = result.stream().map(SidebarUtil::cleanTeamName).collect(Collectors.toList());
		return result;
	}

	public static String cleanTeamName(String s) {
		StringBuilder sb = new StringBuilder();
		for (char c : s.toCharArray()) if ((c >= 21 && c <= 126) || c == 167) sb.append(c);
		return sb.toString();
	}
}
