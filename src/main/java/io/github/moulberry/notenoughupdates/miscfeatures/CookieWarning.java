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

package io.github.moulberry.notenoughupdates.miscfeatures;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.miscfeatures.tablisttutorial.TablistAPI;
import io.github.moulberry.notenoughupdates.util.NotificationHandler;
import io.github.moulberry.notenoughupdates.util.Utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Alerte quand le Booster Cookie va finir ou est fini (d'apres la tab list), et duree des effets. */
public class CookieWarning {
	private static boolean hasNotified;
	private static boolean hasCookie = true;
	private static int ticks = 0;

	/** Apres un cookie consomme ou un changement de profil, l'alerte peut se declencher de nouveau. */
	public static void resetNotification() {
		hasNotified = false;
		hasCookie = true;
	}

	/** Appele a chaque tick ; la tab list est lue une fois par seconde. */
	public static void tick() {
		if (++ticks < 20) return;
		ticks = 0;
		var neu = NotEnoughUpdates.INSTANCE;
		if (neu.config == null || !neu.config.notifications.doBoosterNotif || !neu.hasSkyblockScoreboard() || hasNotified) return;

		String timeLine = readTimeLine();
		if (!hasCookie) {
			notify("\u00a7cBooster Cookie Ran Out!", "\u00a77Your Booster Cookie expired!");
			return;
		}
		if (timeLine == null) return;
		long millis = millisRemaining(timeLine);
		if (millis >= 0 && millis / 60 / 1000 < neu.config.notifications.boosterCookieWarningMins) {
			notify("\u00a7cBooster Cookie Running Low!", "\u00a77Your Booster Cookie will expire in " + timeLine);
		}
	}

	private static void notify(String title, String detail) {
		NotificationHandler.displayNotification(Arrays.asList(title, detail), true, true);
		hasNotified = true;
	}

	/** Le temps restant affiche par la tab list, ou null ; met hasCookie a faux si elle le dit inactif. */
	private static String readTimeLine() {
		List<String> lines = new ArrayList<>(TablistAPI.getOptionalWidgetLines(TablistAPI.WidgetNames.ACTIVE_EFFECTS));
		lines.addAll(TablistAPI.getOptionalWidgetLines(TablistAPI.WidgetNames.COOKIE_BUFF));
		String timeLine = null;
		for (int i = 0; i < lines.size(); i++) {
			String line = Utils.cleanColour(lines.get(i)).trim();
			if (line.startsWith("Not active! Obtain booster cookies from the")) {
				hasCookie = false;
				return null;
			}
			if (line.startsWith("Cookie Buff:")) {
				timeLine = line.substring("Cookie Buff:".length()).trim();
				if (timeLine.contains("INACTIVE")) {
					hasCookie = false;
					return null;
				}
			} else if (line.startsWith("Cookie Buff") && i + 1 < lines.size()) {
				timeLine = Utils.cleanColour(lines.get(i + 1)).trim();
			}
		}
		return timeLine;
	}

	/** @return la duree en millisecondes, ou -1 si le texte n'est pas compris. */
	private static long millisRemaining(String timeLine) {
		// comme l'original : moins d'une heure vaut 10 minutes
		if ("Less than an hour".equals(timeLine)) return 10 * 60 * 1000;
		String[] parts = timeLine.replaceAll("(\\d)([smhdMy])", "$1 $2").split(" ");
		long millis = 0;
		try {
			for (int i = 0; i + 1 < parts.length; i += 2) {
				millis += getEffectRemainingInMilliseconds(parts[i + 1], Long.parseLong(parts[i]));
			}
		} catch (NumberFormatException e) {
			return -1;
		}
		return millis == 0 ? -1 : millis;
	}

	public static long getEffectRemainingInMilliseconds(String remainingTimeType, long remainingTime) {
		switch (remainingTimeType.replace(",", "")) {
			case "months":
			case "month":
			case "mo":
			case "M":
				return remainingTime * 24 * 60 * 60 * 1000 * 30;
		}
		switch (remainingTimeType.toLowerCase(Locale.ROOT).replace(",", "")) {
			case "years":
			case "year":
			case "y":
				return remainingTime * 24 * 60 * 60 * 1000 * 30 * 12;
			case "months":
			case "month":
			case "mo":
				return remainingTime * 24 * 60 * 60 * 1000 * 30;
			case "days":
			case "day":
			case "d":
				return remainingTime * 24 * 60 * 60 * 1000;
			case "hours":
			case "hour":
			case "h":
				return remainingTime * 60 * 60 * 1000;
			case "minutes":
			case "minute":
			case "m":
				return remainingTime * 60 * 1000;
			case "seconds":
			case "second":
			case "s":
				return remainingTime * 1000;
		}
		return remainingTime;
	}

	/** Vrai si le Booster Cookie est actif (fin enregistree par l overlay Timers / le menu Booster Cookie). */
	public static boolean hasActiveBoosterCookie() {
		var hidden = io.github.moulberry.notenoughupdates.NotEnoughUpdates.INSTANCE.config.getProfileSpecific();
		return hidden != null && hidden.cookieBuffRemaining > System.currentTimeMillis();
	}
}
