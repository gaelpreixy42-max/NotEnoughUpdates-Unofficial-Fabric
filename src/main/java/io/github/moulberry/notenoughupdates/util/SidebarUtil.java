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
