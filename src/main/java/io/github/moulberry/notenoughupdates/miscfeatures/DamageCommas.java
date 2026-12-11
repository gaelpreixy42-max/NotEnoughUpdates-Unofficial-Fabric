/*
 * Copyright (C) 2022-2023 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscfeatures;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.neu.unofficial.util.LegacyText;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Raccourcit les gros nombres de degats flottants (style 2 des indicateurs de degats). */
public class DamageCommas {
	private static final Map<Entity, Component> replacementMap = new WeakHashMap<>();
	private static final Component NONE = Component.empty();

	private static final String[] COLOURS = {"\u00a7f", "\u00a7e", "\u00a76", "\u00a7c", "\u00a7c", "\u00a7f"};
	private static final char STAR = '\u2727';
	private static final char OVERLOAD_STAR = '\u272F';
	private static final Pattern PATTERN_CRIT = Pattern.compile("\u00a7f" + STAR + "((?:\u00a7.\\d(?:\u00a7.,)?)+)\u00a7." + STAR + "(.*)");
	private static final String SPECIAL = "[\u2694+\u2727\u2764\u265e\u2604\u2737\ufb17\u272f]*";
	private static final Pattern PATTERN_NO_CRIT = Pattern.compile("(\u00a7.)([\\d+,]*)(.*)" + SPECIAL);
	private static final Pattern OVERLOAD_PATTERN = Pattern.compile("(\u00a7.)" + OVERLOAD_STAR + "((?:\u00a7.[\\d,])+)(\u00a7.)" + OVERLOAD_STAR + "\u00a7r");

	/** @return le nom a afficher (l'original si inchange). */
	public static Component replaceName(Entity entity, Component name) {
		if (name == null || !entity.hasCustomName()) return name;
		if (!NotEnoughUpdates.INSTANCE.config.misc.damageIndicatorStyle2) return name;
		if (!NotEnoughUpdates.INSTANCE.hasSkyblockScoreboard()) return name;

		Component cached = replacementMap.get(entity);
		if (cached != null) return cached == NONE ? name : cached;

		String formatted = LegacyText.toLegacy(name);
		boolean crit = false;
		String numbers, prefix, suffix;

		Matcher mCrit = PATTERN_CRIT.matcher(formatted);
		Matcher mOver = OVERLOAD_PATTERN.matcher(formatted);
		if (mCrit.matches()) {
			crit = true;
			numbers = Utils.cleanColour(mCrit.group(1)).replace(",", "");
			prefix = "\u00a7f" + STAR;
			suffix = "\u00a7f" + STAR + mCrit.group(2);
		} else if (mOver.matches()) {
			crit = true;
			numbers = Utils.cleanColour(mOver.group(2)).replace(",", "");
			prefix = mOver.group(1) + OVERLOAD_STAR;
			suffix = mOver.group(3) + OVERLOAD_STAR + "\u00a7r";
		} else {
			Matcher mNo = PATTERN_NO_CRIT.matcher(formatted);
			if (mNo.matches()) {
				numbers = mNo.group(2).replace(",", "");
				prefix = mNo.group(1);
				suffix = "\u00a7r" + (mNo.group(3).contains("\u265e") ? "\u00a7d" + mNo.group(3) : mNo.group(3));
			} else {
				replacementMap.put(entity, NONE);
				return name;
			}
		}

		String shortened;
		try {
			int number = Integer.parseInt(numbers);
			if (number <= 999) return name; // pas mis en cache : le texte peut encore changer
			shortened = Utils.shortNumberFormat(number, 0);
		} catch (NumberFormatException e) {
			replacementMap.put(entity, NONE);
			return name;
		}

		if (crit) {
			StringBuilder sb = new StringBuilder();
			int i = 0;
			for (char c : shortened.toCharArray()) {
				sb.append(c == ',' ? "\u00a77" : COLOURS[i++ % COLOURS.length]).append(c);
			}
			shortened = sb.toString();
		}

		Component result = Utils.legacy(prefix + shortened + suffix);
		replacementMap.put(entity, result);
		return result;
	}
}
