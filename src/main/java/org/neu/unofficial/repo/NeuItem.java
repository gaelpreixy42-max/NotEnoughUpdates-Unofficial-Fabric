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
