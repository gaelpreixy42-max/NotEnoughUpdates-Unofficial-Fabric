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

import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;

/** Constantes du repo (constants/*.json). */
public class Constants {
	public static JsonObject BONUSES, DISABLE, ENCHANTS, LEVELING, MISC, PETNUMS, PETS, PARENTS, ESSENCECOSTS,
		FAIRYSOULS, REFORGESTONES, TROPHYFISH, WEIGHT, RNGSCORE, ABIPHONE, ESSENCESHOPS, SBLEVELS, MUSEUM, BESTIARY,
		SACKS, HOPPITY, DYES, GEMSTONES, GARDEN, ANIMATEDSKULLS;

	public static void reload() {
		BONUSES = getConstant("bonuses");
		DISABLE = getConstant("disable");
		ENCHANTS = getConstant("enchants");
		LEVELING = getConstant("leveling");
		MISC = getConstant("misc");
		PETNUMS = getConstant("petnums");
		PETS = getConstant("pets");
		PARENTS = getConstant("parents");
		ESSENCECOSTS = getConstant("essencecosts");
		FAIRYSOULS = getConstant("fairy_souls");
		REFORGESTONES = getConstant("reforgestones");
		TROPHYFISH = getConstant("trophyfish");
		WEIGHT = getConstant("weight");
		RNGSCORE = getConstant("rngscore");
		ABIPHONE = getConstant("abiphone");
		ESSENCESHOPS = getConstant("essenceshops");
		SBLEVELS = getConstant("sblevels");
		MUSEUM = getConstant("museum");
		BESTIARY = getConstant("bestiary");
		SACKS = getConstant("sacks");
		HOPPITY = getConstant("hoppity");
		DYES = getConstant("dyes");
		GEMSTONES = getConstant("gemstones");
		GARDEN = getConstant("garden");
		ANIMATEDSKULLS = getConstant("animatedskulls");
		parseEssenceCosts();
		PetLevelingHook.clear();
	}

	private static boolean essenceRecipesRegistered = false;

	public static void parseEssenceCosts() {
		if (ESSENCECOSTS == null || essenceRecipesRegistered) return;
		essenceRecipesRegistered = true;
		for (java.util.Map.Entry<String, com.google.gson.JsonElement> entry : ESSENCECOSTS.entrySet()) {
			try {
				var parsed = io.github.moulberry.notenoughupdates.recipes.EssenceUpgrades.parseFromEssenceCostEntry(entry);
				if (parsed != null) NotEnoughUpdates.INSTANCE.manager.registerNeuRecipe(parsed);
			} catch (Exception e) {
				NotEnoughUpdates.LOGGER.warn("[NEU] essencecosts : " + entry.getKey(), e);
			}
		}
	}

	/** Permet aux caches dependant du repo (PetLeveling) d'etre vides au rechargement. */
	public static final class PetLevelingHook {
		private static Runnable hook = () -> {};
		public static void set(Runnable r) { hook = r; }
		static void clear() { hook.run(); }
	}

	public static JsonObject getConstant(String name) {
		java.io.File file = new java.io.File(NotEnoughUpdates.INSTANCE.manager.repoLocation, "constants/" + name + ".json");
		if (!file.exists()) return null;
		try (var reader = java.nio.file.Files.newBufferedReader(file.toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
			return NotEnoughUpdates.INSTANCE.getGson().fromJson(reader, JsonObject.class);
		} catch (Exception e) {
			return null;
		}
	}
}
