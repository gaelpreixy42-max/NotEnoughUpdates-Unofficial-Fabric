package io.github.moulberry.notenoughupdates.miscfeatures.tablisttutorial;

import io.github.moulberry.notenoughupdates.util.TabListUtils;
import io.github.moulberry.notenoughupdates.util.Utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Port de TablistAPI (lecture seule). L'original ajoutait en plus une file de commandes pour activer les widgets du tab
 * (TablistTaskQueue) ; ce comportement automatise n'est pas repris : si un widget manque, l'utilisateur l'active lui-meme.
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
		return lines(widget);
	}

	public static List<String> getWidgetLinesWithoutNotification(WidgetNames widget) {
		return lines(widget);
	}

	public static List<String> getOptionalWidgetLines(WidgetNames widget) {
		return lines(widget);
	}

	private static List<String> lines(WidgetNames widget) {
		Pattern regex = widget.regex != null ? widget.regex : Pattern.compile(Pattern.quote(widget + ":"));
		List<String> list = new ArrayList<>();
		for (String entry : TabListUtils.getTabList()) {
			if (!list.isEmpty()) {
				if (entry.equals("§r") || entry.startsWith("§r§")) break;
				if (entry.equals("§r               §r§3§lInfo§r")) continue;
				list.add(entry);
			} else if (regex.matcher(Utils.cleanColour(entry)).matches()) {
				list.add(entry);
			}
		}
		return list;
	}
}
