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

import java.util.Map;

/**
 * Convertit les identifiants d'items de 1.8.9 (id + damage) vers les identifiants modernes.
 * Le NEU-REPO utilise encore ces anciens identifiants pour une partie de ses items.
 */
public final class LegacyItems {
	private LegacyItems() {}

	/** Ordre des couleurs par valeur de damage (laine, verre teinte, tapis, terre cuite...). */
	private static final String[] COLORS = {
		"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
		"light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
	};
	private static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};
	private static final String[] DYES = {
		"ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli", "purple_dye", "cyan_dye", "light_gray_dye",
		"gray_dye", "pink_dye", "lime_dye", "yellow_dye", "light_blue_dye", "magenta_dye", "orange_dye", "bone_meal"
	};
	private static final String[] RED_FLOWERS = {
		"poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "oxeye_daisy"
	};
	private static final String[] DOUBLE_PLANTS = {"sunflower", "lilac", "tall_grass", "large_fern", "rose_bush", "peony"};
	private static final String[] SKULLS = {
		"skeleton_skull", "wither_skeleton_skull", "zombie_head", "player_head", "creeper_head"
	};
	private static final Map<Integer, String> SPAWN_EGGS = Map.of(
		0, "pig", 66, "witch", 92, "cow", 120, "villager");

	private static final Map<String, String> RENAMES = Map.ofEntries(
		Map.entry("fireworks", "firework_rocket"), Map.entry("firework_charge", "firework_star"),
		Map.entry("waterlily", "lily_pad"), Map.entry("slime", "slime_block"),
		Map.entry("melon_block", "melon"), Map.entry("deadbush", "dead_bush"),
		Map.entry("speckled_melon", "glistering_melon_slice"), Map.entry("reeds", "sugar_cane"),
		Map.entry("noteblock", "note_block"), Map.entry("boat", "oak_boat"), Map.entry("web", "cobweb"),
		Map.entry("netherbrick", "nether_brick"), Map.entry("mob_spawner", "spawner"),
		Map.entry("fence_gate", "oak_fence_gate"), Map.entry("fence", "oak_fence"),
		Map.entry("brick_block", "bricks"), Map.entry("wooden_pressure_plate", "oak_pressure_plate"),
		Map.entry("wooden_door", "oak_door"), Map.entry("wooden_button", "oak_button"),
		Map.entry("stone_slab2", "red_sandstone_slab"), Map.entry("snow_layer", "snow"),
		Map.entry("sign", "oak_sign"), Map.entry("quartz_ore", "nether_quartz_ore"),
		Map.entry("monster_egg", "infested_stone"), Map.entry("lit_pumpkin", "jack_o_lantern"),
		Map.entry("hardened_clay", "terracotta"), Map.entry("grass", "grass_block"),
		Map.entry("golden_rail", "powered_rail"), Map.entry("bed", "red_bed"),
		Map.entry("trapdoor", "oak_trapdoor")
	);

	/** Retourne l'identifiant moderne (sans namespace) pour un ancien id + damage, ou {@code legacyId} si inconnu. */
	public static String modernId(String legacyId, int damage) {
		String id = legacyId.startsWith("minecraft:") ? legacyId.substring(10) : legacyId;
		int d = Math.max(0, damage);
		return switch (id) {
			case "wool" -> color(d) + "_wool";
			case "carpet" -> color(d) + "_carpet";
			case "stained_glass" -> color(d) + "_stained_glass";
			case "stained_glass_pane" -> color(d) + "_stained_glass_pane";
			case "stained_hardened_clay" -> color(d) + "_terracotta";
			case "banner" -> color(15 - Math.min(d, 15)) + "_banner"; // ordre inverse des autres items
			case "dye" -> DYES[Math.min(d, 15)];
			case "skull" -> SKULLS[Math.min(d, SKULLS.length - 1)];
			case "fish" -> new String[]{"cod", "salmon", "tropical_fish", "pufferfish"}[Math.min(d, 3)];
			case "cooked_fish" -> d == 1 ? "cooked_salmon" : "cooked_cod";
			case "spawn_egg" -> SPAWN_EGGS.getOrDefault(d, "pig") + "_spawn_egg";
			case "red_flower" -> RED_FLOWERS[Math.min(d, RED_FLOWERS.length - 1)];
			case "yellow_flower" -> "dandelion";
			case "double_plant" -> DOUBLE_PLANTS[Math.min(d, DOUBLE_PLANTS.length - 1)];
			case "tallgrass" -> d == 2 ? "fern" : d == 0 ? "dead_bush" : "short_grass";
			case "log" -> WOODS[d % 4] + "_log";
			case "log2" -> WOODS[4 + d % 2] + "_log";
			case "planks" -> WOODS[Math.min(d, 5)] + "_planks";
			case "leaves" -> WOODS[d % 4] + "_leaves";
			case "leaves2" -> WOODS[4 + d % 2] + "_leaves";
			case "sapling" -> WOODS[Math.min(d, 5)] + "_sapling";
			case "wooden_slab" -> WOODS[Math.min(d, 5)] + "_slab";
			case "stonebrick" -> new String[]{"stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks"}[Math.min(d, 3)];
			default -> {
				if (id.startsWith("record_")) yield "music_disc_" + id.substring(7);
				yield RENAMES.getOrDefault(id, id);
			}
		};
	}

	private static String color(int d) { return COLORS[Math.min(d, 15)]; }
}
