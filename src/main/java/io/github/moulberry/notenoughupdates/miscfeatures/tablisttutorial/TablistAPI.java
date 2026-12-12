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

package io.github.moulberry.notenoughupdates.miscfeatures.tablisttutorial;

import io.github.moulberry.notenoughupdates.util.TabListUtils;
import io.github.moulberry.notenoughupdates.util.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Port de TablistAPI : lit les widgets du tab. Un widget manquant est signale a TablistTutorial,
 * qui montre comment l'activer (le joueur clique lui-meme).
 */
public class TablistAPI {
	public enum WidgetNames {
		COMMISSIONS(null),
		SKILLS(Pattern.compile("Skills:( .*)?")),
		DUNGEON_SKILLS(Pattern.compile("Skills: (.*)")),
		TRAPPER(null),
		FORGE(Pattern.compile("Forges:( \\(\\d/\\d\\))?")),
		POWDER(Pattern.compile(Pattern.quote("Powders:"))),
		PROFILE(Pattern.compile("Profile: ([A-Za-z]+)( .*)?")),
		ACTIVE_EFFECTS(Pattern.compile("Active Effects(: \\(\\d+\\))?")),
		COOKIE_BUFF(Pattern.compile("Cookie Buff")),
		PET(null);

		public final Pattern regex;

		WidgetNames(Pattern regex) {
			this.regex = regex;
		}

		@Override
		public String toString() {
			StringBuilder sb = new StringBuilder();
			for (String part : name().toLowerCase(Locale.ROOT).split("_")) {
				if (sb.length() > 0) sb.append(' ');
				sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
			}
			return sb.toString();
		}
	}

	public static List<String> getWidgetLines(WidgetNames widget) {
		return lines(widget, true, true);
	}

	public static List<String> getWidgetLinesWithoutNotification(WidgetNames widget) {
		return lines(widget, true, false);
	}

	public static List<String> getOptionalWidgetLines(WidgetNames widget) {
		return lines(widget, false, false);
	}

	private static List<String> lines(WidgetNames widget, boolean queue, boolean notify) {
		TablistTutorial.checkWorld();
		boolean filled = false;
		Pattern regex = widget.regex != null ? widget.regex : Pattern.compile(Pattern.quote(widget + ":"));
		List<String> list = new ArrayList<>();
		for (String entry : TabListUtils.getTabList()) {
			if (entry.contains("§r")) filled = true;
			if (!list.isEmpty()) {
				if (entry.equals("§r") || entry.startsWith("§r§")) break;
				if (entry.equals("§r               §r§3§lInfo§r")) continue;
				list.add(entry);
			} else if (regex.matcher(Utils.cleanColour(entry)).matches()) {
				list.add(entry);
			}
		}
		if (queue && list.isEmpty() && filled) TablistTutorial.missing(widget, notify);
		return list;
	}
}
