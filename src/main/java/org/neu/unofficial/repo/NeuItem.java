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

package org.neu.unofficial.repo;

import java.util.List;
import java.util.Map;

/** Un item du NEU-REPO (fichier items/&lt;INTERNAL_NAME&gt;.json). */
public record NeuItem(
	String internalName,
	String itemId,
	int damage,
	String displayName,
	List<String> lore,
	Map<String, String> recipe,
	String nbtTag
) {
	/** Nom sans codes couleur, en minuscules, pour la recherche. */
	public String searchName() {
		return stripFormatting(displayName).toLowerCase();
	}

	public static String stripFormatting(String s) {
		StringBuilder sb = new StringBuilder(s.length());
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '\u00a7' && i + 1 < s.length()) {
				i++;
			} else {
				sb.append(c);
			}
		}
		return sb.toString();
	}

	/** Ingredient d'une case de recette : {@code ID:quantite}. Retourne null si la case est vide. */
	public static Ingredient parseIngredient(String raw) {
		if (raw == null || raw.isEmpty()) return null;
		int idx = raw.lastIndexOf(':');
		if (idx < 0) return new Ingredient(raw, 1);
		try {
			return new Ingredient(raw.substring(0, idx), Integer.parseInt(raw.substring(idx + 1)));
		} catch (NumberFormatException e) {
			return new Ingredient(raw, 1);
		}
	}

	public record Ingredient(String internalName, int count) {}
}
