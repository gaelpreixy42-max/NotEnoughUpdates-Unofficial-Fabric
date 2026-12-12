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

package org.neu.unofficial;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.compat.Keyboard;
import io.github.moulberry.notenoughupdates.core.util.StringUtils;
import io.github.moulberry.notenoughupdates.util.Constants;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Statistiques des pierres de reforge par rarete (port de ItemTooltipListener) :
 * Maj affiche / masque, fleches gauche / droite changent de rarete.
 */
public final class ReforgeStoneStats {
	private ReforgeStoneStats() {}

	private static final Set<String> PERCENT = Set.of("bonus_attack_speed", "crit_damage", "crit_chance", "sea_creature_chance", "ability_damage");
	private static final Map<String, String> RARITY = Map.of(
		"COMMON", "\u00a7f\u00a7lCOMMON", "UNCOMMON", "\u00a7a\u00a7lUNCOMMON", "RARE", "\u00a79\u00a7lRARE",
		"EPIC", "\u00a75\u00a7lEPIC", "LEGENDARY", "\u00a76\u00a7lLEGENDARY", "MYTHIC", "\u00a7d\u00a7lMYTHIC",
		"SPECIAL", "\u00a7c\u00a7lSPECIAL", "VERY SPECIAL", "\u00a7c\u00a7lVERY SPECIAL", "DIVINE", "\u00a7b\u00a7lDIVINE");

	private static String currentRarity = "COMMON";
	private static boolean show = true, pressedShift = false, pressedArrow = false;

	/** Position (apres la ligne "Reforge Stone") et lignes a inserer, ou null si l'objet n'est pas une pierre de reforge. */
	public static Insert linesFor(List<String> tooltip, String internalName) {
		var neu = NotEnoughUpdates.INSTANCE;
		JsonObject stones = Constants.REFORGESTONES;
		if (internalName == null || neu == null || neu.config == null || !neu.config.tooltipTweaks.showReforgeStats
			|| stones == null || !stones.has(internalName)) return null;
		int at = -1;
		for (int i = 0; i < tooltip.size(); i++) {
			if (tooltip.get(i).replaceAll("\u00a7.", "").trim().equals("Reforge Stone")) { at = i + 1; break; }
		}
		if (at < 0) return null;

		boolean shift = Minecraft.getInstance().hasShiftDown();
		if (!pressedShift && shift) show = !show;
		pressedShift = shift;

		List<String> out = new ArrayList<>();
		out.add("");
		out.add("\u00a78[Press SHIFT to " + (show ? "hide" : "show") + " extra info]");

		JsonObject info = stones.getAsJsonObject(internalName);
		JsonArray required = info.has("requiredRarities") ? info.getAsJsonArray("requiredRarities") : new JsonArray();
		if (!show || required.size() == 0) return new Insert(at, out);

		List<String> rarities = new ArrayList<>();
		for (JsonElement e : required) rarities.add(e.getAsString());
		int index = rarities.indexOf(currentRarity);
		if (index < 0) index = rarities.size() - 1;

		boolean left = Keyboard.isKeyDown(Keyboard.KEY_LEFT);
		boolean right = Keyboard.isKeyDown(Keyboard.KEY_RIGHT);
		if (!pressedArrow && (left || right)) {
			index = Math.max(0, Math.min(rarities.size() - 1, index + (left ? -1 : 1)));
			currentRarity = rarities.get(index);
		}
		pressedArrow = left || right;
		String rarity = rarities.get(index);

		String reforgeName = Utils.getElementAsString(info.get("reforgeName"), "");
		JsonElement abilityE = info.get("reforgeAbility");
		String ability = null;
		if (abilityE != null && abilityE.isJsonPrimitive()) ability = abilityE.getAsString();
		else if (abilityE != null && abilityE.isJsonObject() && abilityE.getAsJsonObject().has(rarity)) {
			ability = abilityE.getAsJsonObject().get(rarity).getAsString();
		}
		if (ability != null && !ability.isEmpty()) {
			String text = (reforgeName.isEmpty() ? "Bonus: " : reforgeName + " Bonus: ") + "\u00a77" + ability;
			wrap(out, text, 32);
			out.add("");
		}

		out.add("\u00a79Stats for " + RARITY.getOrDefault(rarity, rarity) + "\u00a79: [\u00a7l\u2190 \u00a79Switch \u00a7l\u2192\u00a79]");

		JsonElement statsE = info.get("reforgeStats");
		if (statsE != null && statsE.isJsonObject()) {
			JsonElement forRarity = statsE.getAsJsonObject().get(rarity);
			if (forRarity != null && forRarity.isJsonObject()) {
				var sorted = new TreeMap<String, JsonElement>();
				for (var e : forRarity.getAsJsonObject().entrySet()) sorted.put(e.getKey(), e.getValue());
				for (var e : sorted.entrySet()) {
					if (!e.getValue().isJsonPrimitive() || !e.getValue().getAsJsonPrimitive().isNumber()) continue;
					float n = e.getValue().getAsFloat();
					String value = n % 1 == 0 ? String.valueOf(Math.round(n)) : Utils.floatToString(n, 1);
					out.add("  \u00a77" + pretty(e.getKey()) + ": \u00a7a" + (n >= 0 ? "+" : "") + value + (PERCENT.contains(e.getKey()) ? "%" : ""));
				}
			}
		}

		JsonElement costs = info.get("reforgeCosts");
		int cost = -1;
		if (costs != null && costs.isJsonPrimitive()) cost = (int) Utils.getElementAsFloat(costs, -1);
		else if (costs != null && costs.isJsonObject()) cost = (int) Utils.getElementAsFloat(costs.getAsJsonObject().get(rarity), -1);
		if (cost >= 0) {
			out.add("");
			out.add("\u00a79Apply Cost: \u00a76" + StringUtils.formatNumber(cost) + " coins");
		}
		return new Insert(at, out);
	}

	private static String pretty(String key) {
		StringBuilder sb = new StringBuilder();
		for (String w : key.split("_")) {
			if (w.isEmpty()) continue;
			if (sb.length() > 0) sb.append(' ');
			sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase(java.util.Locale.ROOT));
		}
		return sb.toString();
	}

	/** Decoupe la description de la capacite ; la couleur grise est reprise sur chaque ligne. */
	private static void wrap(List<String> out, String text, int width) {
		StringBuilder line = new StringBuilder("\u00a79");
		int length = 0;
		for (String word : text.split(" ")) {
			int w = word.replaceAll("\u00a7.", "").length();
			if (length > 0 && length + 1 + w > width) {
				out.add(line.toString());
				line = new StringBuilder("  \u00a77");
				length = 0;
			}
			if (length > 0) line.append(' ');
			line.append(word);
			length += w + 1;
		}
		out.add(line.toString());
	}

	public record Insert(int index, List<String> lines) {}
}
