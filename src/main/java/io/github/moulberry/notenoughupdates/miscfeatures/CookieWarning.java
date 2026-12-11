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

import java.util.Locale;

/** Version reduite : seul le calcul de duree des effets (utilise par l'overlay Timers) est porte. */
public class CookieWarning {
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
