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

package org.neu.unofficial.util;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Support des resource packs SkyBlock (pack officiel Hypixel et packs communautaires) pour les objets de la
 * liste NEU : on cherche, parmi les definitions d'objets (assets/&lt;namespace&gt;/items/...) des packs actifs,
 * celle dont le nom de fichier correspond a l'internal name, et on la pose en composant item_model.
 */
public final class ResourcePackItemModels {
	private static Map<String, Identifier> index = new HashMap<>();
	/** Toutes les definitions d'objets chargees, celles du jeu comprises. */
	private static Set<Identifier> defined = new HashSet<>();
	private static final Pattern NBT_MODEL = Pattern.compile("ItemModel:\"([a-z0-9_.-]+:[a-z0-9_./-]+)\"");
	private static String fingerprint = null;
	private static long lastCheck = 0;

	private ResourcePackItemModels() {}

	/** Retourne true si les packs actifs ont change depuis le dernier appel (les caches d'objets doivent etre vides). */
	public static synchronized boolean refreshIfNeeded() {
		long now = System.currentTimeMillis();
		if (now - lastCheck < 1000) return false;
		lastCheck = now;
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getResourcePackRepository() == null) return false;
		String fp = mc.getResourceManager().listPacks().map(pack -> pack.packId())
			.collect(java.util.stream.Collectors.joining("|"));
		if (fp.equals(fingerprint)) return false;
		boolean first = fingerprint == null;
		fingerprint = fp;
		rebuild(mc);
		return !first || !index.isEmpty();
	}

	private static void rebuild(Minecraft mc) {
		Map<String, Identifier> map = new HashMap<>();
		Set<Identifier> all = new HashSet<>();
		try {
			// Ordre des packs actifs : du moins prioritaire au plus prioritaire (le dernier est au-dessus).
			java.util.List<String> order = new java.util.ArrayList<>(mc.getResourcePackRepository().getSelectedIds());
			Map<String, Integer> rank = new HashMap<>();
			var found = mc.getResourceManager().listResourceStacks("items", id -> id.getPath().endsWith(".json"));
			for (var entry : found.entrySet()) {
				Identifier res = entry.getKey();
				var stack = entry.getValue();
				int r = stack.isEmpty() ? -1 : order.indexOf(stack.get(stack.size() - 1).sourcePackId());
				String ns = res.getNamespace();
				String path = res.getPath(); // items/item/combat_1/arack.json
				String model = path.substring("items/".length(), path.length() - ".json".length());
				all.add(Identifier.fromNamespaceAndPath(ns, model));
				if (ns.equals("minecraft")) continue;
				String stem = model.substring(model.lastIndexOf('/') + 1).toUpperCase();
				Identifier modelId = Identifier.fromNamespaceAndPath(ns, model);
				// Le pack le plus haut dans la liste des packs l'emporte ; a rang egal, le pack officiel Hypixel.
				Integer old = rank.get(stem);
				if (old == null || r > old || (r == old && ns.equals("hypixel_skyblock"))) {
					map.put(stem, modelId);
					rank.put(stem, r);
				}
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		index = map;
		defined = all;
	}

	/**
	 * Modele d'un objet du repo. Un pack communautaire qui porte le nom interne l'emporte ; sinon le modele
	 * ItemModel du NBT, celui que le serveur envoie (le pack Hypixel ne le nomme pas toujours comme l'objet,
	 * et ces objets sont du papier sans lui) ; sinon le modele du meme nom.
	 */
	public static Identifier modelFor(String internalName, String nbt) {
		Identifier named = internalName == null ? null : index.get(internalName.toUpperCase());
		if (named != null && !named.getNamespace().equals("hypixel_skyblock")) return named;
		if (nbt != null) {
			Matcher m = NBT_MODEL.matcher(nbt);
			if (m.find()) {
				Identifier sent = Identifier.tryParse(m.group(1));
				if (sent != null && defined.contains(sent)) return sent;
			}
		}
		return named;
	}
}
