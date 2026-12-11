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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Port d'XPInformation : lit l'XP de competence dans l'action bar (la lecture via le tab n'est pas reprise). */
public class XPInformation {
	private static final XPInformation INSTANCE = new XPInformation();

	public static XPInformation getInstance() {
		return INSTANCE;
	}

	public static class SkillInfo {
		public int level;
		public double totalXp;
		public double currentXp;
		public double currentXpMax;
		public boolean fromApi = false;
	}

	private final HashMap<String, SkillInfo> skillInfoMap = new HashMap<>();
	public HashMap<String, Float> updateWithPercentage = new HashMap<>();
	public HashMap<String, Float> increment = new HashMap<>();

	private static final Pattern SKILL_PATTERN = Pattern.compile(
		"\\+(\\d+(?:,\\d+)*(?:\\.\\d+)?) (.+) \\((\\d+(?:,\\d+)*(?:\\.\\d+)?)/(\\d+(?:,\\d+)*(?:\\.\\d+)?)\\)");
	private static final Pattern SKILL_PATTERN_MULTIPLIER =
		Pattern.compile("\\+(\\d+(?:,\\d+)*(?:\\.\\d+)?) (.+) \\((\\d+(?:,\\d+)*(?:\\.\\d+)?)/(\\d+(?:k|m|b))\\)");
	private static final Pattern SKILL_PATTERN_PERCENTAGE =
		Pattern.compile("\\+(\\d+(?:,\\d+)*(?:\\.\\d+)?) (.+) \\((\\d\\d?(?:\\.\\d\\d?)?)%\\)");

	public HashMap<String, SkillInfo> getSkillInfoMap() {
		return skillInfoMap;
	}

	public @Nullable SkillInfo getSkillInfo(String skillName) {
		return skillInfoMap.get(skillName.toLowerCase(Locale.ROOT));
	}

	public @Nullable SkillInfo getSkillInfo(String skillName, boolean isHighlyInterested) {
		return getSkillInfo(skillName);
	}

	private String lastActionBar = null;

	/** Appele pour chaque message d'action bar. */
	public void onActionBar(String raw) {
		JsonObject leveling = Constants.LEVELING;
		if (leveling == null) return;
		String actionBar = Utils.cleanColour(raw);
		if (lastActionBar != null && lastActionBar.equalsIgnoreCase(actionBar)) return;
		lastActionBar = actionBar;

		for (String component : actionBar.split("  ")) {
			component = component.trim();
			if (component.isEmpty()) continue;
			Matcher matcher = SKILL_PATTERN.matcher(component);
			if (matcher.matches()) {
				store(leveling, matcher.group(2), parse(matcher.group(3)), parse(matcher.group(4)));
				return;
			}
			matcher = SKILL_PATTERN_PERCENTAGE.matcher(component);
			if (matcher.matches()) {
				String skill = matcher.group(2).toLowerCase(Locale.ROOT);
				updateWithPercentage.put(skill, Float.parseFloat(matcher.group(3)));
				increment.put(skill, parse(matcher.group(1)));
				continue;
			}
			matcher = SKILL_PATTERN_MULTIPLIER.matcher(component);
			if (matcher.matches()) {
				String maxS = matcher.group(4);
				float mult = 1;
				if (maxS.endsWith("k")) mult = 1000;
				else if (maxS.endsWith("m")) mult = 1000000;
				else if (maxS.endsWith("b")) mult = 1000000000;
				float max = Float.parseFloat(maxS.substring(0, maxS.length() - 1)) * mult;
				store(leveling, matcher.group(2), parse(matcher.group(3)), max);
				return;
			}
		}
	}

	private static float parse(String s) {
		return Float.parseFloat(s.replace(",", ""));
	}

	private void store(JsonObject leveling, String skill, float currentXp, float maxXp) {
		SkillInfo info = new SkillInfo();
		info.currentXp = currentXp;
		info.currentXpMax = maxXp;
		info.totalXp = currentXp;
		JsonArray arr = leveling.getAsJsonArray("leveling_xp");
		for (int i = 0; i < arr.size(); i++) {
			float cap = arr.get(i).getAsFloat();
			if (maxXp > 0 && maxXp <= cap) break;
			info.totalXp += cap;
			info.level++;
		}
		skillInfoMap.put(skill.toLowerCase(Locale.ROOT), info);
	}
}
