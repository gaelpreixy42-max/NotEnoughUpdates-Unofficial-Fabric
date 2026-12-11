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
