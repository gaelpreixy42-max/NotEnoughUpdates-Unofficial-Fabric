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

package io.github.moulberry.notenoughupdates.miscgui.minionhelper;

import com.google.gson.Gson;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.ItemUtils;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ce que le joueur a vu en jeu (menus Collections, Slayer, reputation, Crafted Minions, et chat), garde par profil :
 * permet au Minion Helper de fonctionner sans l'API des profils.
 */
public final class MinionMenuData {
	private MinionMenuData() {}

	public static final class Data {
		public Map<String, Integer> collections = new HashMap<>(), slayers = new HashMap<>(), reputation = new HashMap<>();
		public Set<String> crafted = new HashSet<>();
		public Set<Integer> pagesSeen = new HashSet<>();
		public int pageCount = 1;
	}

	private static final Gson GSON = new Gson();
	private static final Pattern NUMBERED = Pattern.compile("^(.+) ([IVXL]+)$");
	private static final Pattern SLAYER = Pattern.compile("(Zombie|Spider|Wolf|Enderman|Blaze|Vampire) Slayer:? LVL (\\d+)");
	private static final Pattern REPUTATION = Pattern.compile("(Mage|Barbarian) Reputation: ?([\\d,]+)");
	private static final Pattern CHAT_COLLECTION = Pattern.compile("(?m)^\\s*COLLECTION LEVEL UP (.+?) (?:[IVXL]+➜)?([IVXL]+)\\s*$");
	private static final Pattern CHAT_SLAYER = Pattern.compile("(?m)^\\s*(Zombie|Spider|Wolf|Enderman|Blaze|Vampire) Slayer LVL (\\d+)");

	private static Map<String, Data> profiles;
	private static Data current = new Data();
	private static String currentName;
	private static boolean dirty = false;

	public static Data get() {
		return current;
	}

	private static File file() {
		return new File(NotEnoughUpdates.INSTANCE.getNeuDir(), "minion_helper_data.json");
	}

	public static void select(String profile) {
		if (profile == null || profile.equals(currentName)) return;
		if (profiles == null) {
			profiles = new HashMap<>();
			try {
				if (file().isFile()) {
					Map<String, Data> read = GSON.fromJson(Files.readString(file().toPath(), StandardCharsets.UTF_8),
						new com.google.gson.reflect.TypeToken<HashMap<String, Data>>() {}.getType());
					if (read != null) profiles.putAll(read);
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
		currentName = profile;
		current = profiles.computeIfAbsent(profile.toLowerCase(Locale.ROOT), k -> new Data());
	}

	public static void changed() {
		dirty = true;
		MinionData.revision++;
	}

	public static void save() {
		if (!dirty || profiles == null) return;
		dirty = false;
		try {
			Files.writeString(file().toPath(), GSON.toJson(profiles), StandardCharsets.UTF_8);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private static void raise(Map<String, Integer> map, String key, int value) {
		Integer old = map.get(key);
		if (old == null || value > old) {
			map.put(key, value);
			changed();
		}
	}

	/** Noms des collections exigees par au moins un minion. */
	private static Set<String> wantedCollections() {
		Set<String> names = new HashSet<>();
		for (MinionData.Minion minion : MinionData.MINIONS.values()) {
			for (MinionData.Requirement requirement : minion.requirements) {
				if (requirement.kind() == MinionData.Kind.COLLECTION) names.add(requirement.what());
			}
		}
		return names;
	}

	/** Lit le menu ouvert, selon son titre. */
	public static void read(AbstractContainerScreen<?> gui) {
		if (!(gui.getMenu() instanceof ChestMenu menu)) return;
		String title = gui.getTitle().getString();
		boolean collections = title.contains("Collection");
		boolean slayer = title.contains("Slayer");
		Set<String> wanted = collections ? wantedCollections() : Set.of();
		for (int i = 0; i < menu.getRowCount() * 9; i++) {
			ItemStack stack = menu.getSlot(i).getItem();
			if (stack.isEmpty()) continue;
			String name = Utils.cleanColour(stack.getHoverName().getString()).trim();
			if (collections) {
				Matcher matcher = NUMBERED.matcher(name);
				if (matcher.matches() && wanted.contains(matcher.group(1))) {
					raise(current.collections, MinionData.format(matcher.group(1)), Utils.parseRomanNumeral(matcher.group(2)));
				} else if (wanted.contains(name)
						&& BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("gray_dye")) {
					raise(current.collections, MinionData.format(name), 0);
				}
			}
			var tag = ItemUtils.getLegacyTag(stack);
			List<String> lore = tag == null ? List.of() : ItemUtils.getLore(tag);
			for (String raw : lore) {
				String line = Utils.cleanColour(raw);
				if (slayer) {
					Matcher matcher = SLAYER.matcher(line);
					if (matcher.find()) raise(current.slayers, matcher.group(1).toLowerCase(Locale.ROOT), Integer.parseInt(matcher.group(2)));
				}
				reputation(line);
			}
		}
	}

	public static void reputation(String line) {
		Matcher matcher = REPUTATION.matcher(line);
		if (!matcher.find()) return;
		String key = matcher.group(1).toUpperCase(Locale.ROOT);
		int value = Integer.parseInt(matcher.group(2).replace(",", ""));
		// la reputation peut baisser : la derniere valeur vue fait foi
		if (!Integer.valueOf(value).equals(current.reputation.put(key, value))) changed();
	}

	public static void onChat(String text) {
		Matcher matcher = CHAT_COLLECTION.matcher(text);
		if (matcher.find()) {
			raise(current.collections, MinionData.format(matcher.group(1)), Utils.parseRomanNumeral(matcher.group(2)));
		}
		matcher = CHAT_SLAYER.matcher(text);
		if (matcher.find()) raise(current.slayers, matcher.group(1).toLowerCase(Locale.ROOT), Integer.parseInt(matcher.group(2)));
	}
}
